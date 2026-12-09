package com.moez.sentrix;

import android.content.Context;
import android.net.Uri;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.KeyStore;

import java.util.Arrays;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public final class VaultEncryptionManager {

    private VaultEncryptionManager() {
    }

    // =====================================
    // SECURITY CONFIGURATION
    // =====================================

    private static final String KEYSTORE =
            "AndroidKeyStore";

    private static final String KEY_ALIAS =
            "sentrix_vault_master_key_v1";

    private static final String TRANSFORMATION =
            "AES/GCM/NoPadding";

    private static final String VAULT_FOLDER =
            "sentrix_vault";

    private static final String FILE_EXTENSION =
            ".svx";

    private static final int KEY_SIZE = 256;

    private static final int IV_SIZE = 12;

    private static final int TAG_SIZE = 128;

    public static final int MAX_FILE_SIZE =
            10 * 1024 * 1024;

    // Sentrix encrypted file signature
    // and format version.

    private static final byte[] HEADER = {
            'S', 'N', 'T', 'X', 1
    };

    // =====================================
    // ANDROID KEYSTORE MANAGEMENT
    // =====================================

    private static synchronized SecretKey getKey(
            boolean createIfMissing
    ) throws GeneralSecurityException, IOException {

        KeyStore keyStore =
                KeyStore.getInstance(KEYSTORE);

        keyStore.load(null);

        if (keyStore.containsAlias(KEY_ALIAS)) {

            Key key = keyStore.getKey(
                    KEY_ALIAS,
                    null
            );

            if (!(key instanceof SecretKey)) {

                throw new GeneralSecurityException(
                        "Invalid vault encryption key."
                );
            }

            return (SecretKey) key;
        }

        if (!createIfMissing) {

            throw new GeneralSecurityException(
                    "Vault encryption key is unavailable."
            );
        }

        KeyGenerator generator =
                KeyGenerator.getInstance(

                        KeyProperties.KEY_ALGORITHM_AES,

                        KEYSTORE
                );

        KeyGenParameterSpec specification =
                new KeyGenParameterSpec.Builder(

                        KEY_ALIAS,

                        KeyProperties.PURPOSE_ENCRYPT
                                | KeyProperties.PURPOSE_DECRYPT
                )

                        .setKeySize(KEY_SIZE)

                        .setBlockModes(
                                KeyProperties.BLOCK_MODE_GCM
                        )

                        .setEncryptionPaddings(
                                KeyProperties.ENCRYPTION_PADDING_NONE
                        )

                        .setRandomizedEncryptionRequired(true)

                        .build();

        generator.init(specification);

        return generator.generateKey();
    }

    // =====================================
    // PRIVATE VAULT DIRECTORY
    // =====================================

    public static File getVaultDirectory(
            Context context
    ) throws IOException {

        File directory = new File(

                context.getNoBackupFilesDir(),

                VAULT_FOLDER
        );

        if (!directory.exists()
                && !directory.mkdirs()
                && !directory.isDirectory()) {

            throw new IOException(
                    "Unable to create secure vault."
            );
        }

        if (!directory.isDirectory()) {

            throw new IOException(
                    "Invalid vault directory."
            );
        }

        return directory;
    }

    // =====================================
    // ENCRYPT SELECTED FILE
    // =====================================

    public static File encrypt(
            Context context,
            Uri sourceUri
    ) throws IOException, GeneralSecurityException {

        if (sourceUri == null) {

            throw new IOException(
                    "Select a file first."
            );
        }

        byte[] originalData = null;

        File temporaryFile = null;

        try {

            // Read selected file securely.

            try (InputStream input =
                         context.getContentResolver()
                                 .openInputStream(sourceUri)) {

                if (input == null) {

                    throw new IOException(
                            "Unable to read selected file."
                    );
                }

                originalData = readLimited(input);
            }

            // Retrieve or generate encryption key.

            SecretKey key = getKey(true);

            // Initialize encryption.

            Cipher cipher =
                    Cipher.getInstance(TRANSFORMATION);

            cipher.init(
                    Cipher.ENCRYPT_MODE,
                    key
            );

            // Android generates a fresh random IV.

            byte[] iv = cipher.getIV();

            if (iv == null || iv.length != IV_SIZE) {

                throw new GeneralSecurityException(
                        "Unexpected encryption IV."
                );
            }

            // Authenticate the file header.

            cipher.updateAAD(HEADER);

            // Encrypt the original file.

            byte[] encryptedData =
                    cipher.doFinal(originalData);

            // Prepare private vault storage.

            File directory =
                    getVaultDirectory(context);

            temporaryFile = File.createTempFile(

                    "vault_",

                    ".tmp",

                    directory
            );

            // Save header, IV and encrypted data.

            try (FileOutputStream output =
                         new FileOutputStream(temporaryFile)) {

                output.write(HEADER);

                output.write(iv);

                output.write(encryptedData);

                output.flush();

                output.getFD().sync();
            }

            // Publish only the completed encrypted file.

            String encryptedName =
                    temporaryFile.getName()
                            .replace(".tmp", FILE_EXTENSION);

            File encryptedFile = new File(

                    directory,

                    encryptedName
            );

            if (encryptedFile.exists()
                    || !temporaryFile.renameTo(encryptedFile)) {

                throw new IOException(
                        "Unable to save encrypted file."
                );
            }

            temporaryFile = null;

            return encryptedFile;

        } finally {

            // Clear original data from this memory buffer.

            if (originalData != null) {

                Arrays.fill(originalData, (byte) 0);
            }

            // Remove incomplete encrypted files.

            if (temporaryFile != null) {

                temporaryFile.delete();
            }
        }
    }

    // =====================================
    // DECRYPT VAULT FILE
    // =====================================

    public static byte[] decrypt(
            Context context,
            File encryptedFile
    ) throws IOException, GeneralSecurityException {

        File file = validateVaultFile(
                context,
                encryptedFile
        );

        long overhead =
                HEADER.length + IV_SIZE + TAG_SIZE / 8;

        long fileLength = file.length();

        // Validate encrypted file size.

        if (fileLength < overhead
                || fileLength > MAX_FILE_SIZE + overhead) {

            throw new IOException(
                    "Invalid encrypted file size."
            );
        }

        byte[] header =
                new byte[HEADER.length];

        byte[] iv =
                new byte[IV_SIZE];

        byte[] encryptedData =
                new byte[
                        (int) (
                                fileLength
                                        - HEADER.length
                                        - IV_SIZE
                        )
                        ];

        // Read encrypted file structure.

        try (DataInputStream input =
                     new DataInputStream(
                             new FileInputStream(file)
                     )) {

            input.readFully(header);

            if (!Arrays.equals(header, HEADER)) {

                throw new IOException(
                        "Unsupported Sentrix vault file."
                );
            }

            input.readFully(iv);

            input.readFully(encryptedData);

            if (input.read() != -1) {

                throw new IOException(
                        "Encrypted file size has changed."
                );
            }
        }

        // Retrieve existing key.
        // Never generate a replacement for decryption.

        SecretKey key = getKey(false);

        Cipher cipher =
                Cipher.getInstance(TRANSFORMATION);

        GCMParameterSpec specification =
                new GCMParameterSpec(

                        TAG_SIZE,

                        iv
                );

        cipher.init(

                Cipher.DECRYPT_MODE,

                key,

                specification
        );

        cipher.updateAAD(header);

        try {

            // Authentication must succeed before
            // decrypted data is returned.

            return cipher.doFinal(encryptedData);

        } catch (AEADBadTagException exception) {

            throw new GeneralSecurityException(

                    "Vault file is corrupted, modified "
                            + "or encrypted with another key.",

                    exception
            );
        }
    }

    // =====================================
    // LIMITED FILE READING
    // =====================================

    private static byte[] readLimited(
            InputStream input
    ) throws IOException {

        byte[] buffer = new byte[8192];

        long totalBytes = 0;

        try (ByteArrayOutputStream output =
                     new ByteArrayOutputStream()) {

            int bytesRead;

            while ((bytesRead =
                    input.read(buffer)) != -1) {

                if (Thread.currentThread()
                        .isInterrupted()) {

                    throw new IOException(
                            "Encryption cancelled."
                    );
                }

                totalBytes += bytesRead;

                if (totalBytes > MAX_FILE_SIZE) {

                    throw new IOException(
                            "File exceeds the 10 MiB vault limit."
                    );
                }

                output.write(

                        buffer,

                        0,

                        bytesRead
                );
            }

            return output.toByteArray();

        } finally {

            Arrays.fill(buffer, (byte) 0);
        }
    }

    // =====================================
    // VALIDATE PRIVATE VAULT FILE
    // =====================================

    private static File validateVaultFile(
            Context context,
            File file
    ) throws IOException {

        if (file == null) {

            throw new IOException(
                    "No vault file selected."
            );
        }

        File directory =
                getVaultDirectory(context)
                        .getCanonicalFile();

        File checkedFile =
                file.getCanonicalFile();

        if (!directory.equals(
                checkedFile.getParentFile())
                || !checkedFile.isFile()
                || !checkedFile.getName()
                .endsWith(FILE_EXTENSION)) {

            throw new IOException(
                    "Invalid or unavailable vault file."
            );
        }

        return checkedFile;
    }

    // =====================================
    // LIST ENCRYPTED VAULT FILES
    // =====================================

    public static File[] getVaultFiles(
            Context context
    ) throws IOException {

        File directory =
                getVaultDirectory(context);

        File[] files = directory.listFiles(

                file -> file.isFile()

                        && file.getName()
                        .endsWith(FILE_EXTENSION)
        );

        if (files == null) {

            throw new IOException(
                    "Unable to read vault files."
            );
        }

        Arrays.sort(

                files,

                (first, second) -> Long.compare(

                        second.lastModified(),

                        first.lastModified()
                )
        );

        return files;
    }

    // =====================================
    // DELETE ENCRYPTED VAULT FILE
    // =====================================

    public static boolean deleteVaultFile(
            Context context,
            File file
    ) throws IOException {

        File checkedFile =
                validateVaultFile(context, file);

        return checkedFile.delete();
    }

    // =====================================
    // CALCULATE VAULT STORAGE USAGE
    // =====================================

    public static long getVaultStorageUsage(
            Context context
    ) throws IOException {

        long totalBytes = 0;

        for (File file : getVaultFiles(context)) {

            totalBytes += file.length();
        }

        return totalBytes;
    }

    // =====================================
    // CALCULATE NUMBER OF VAULT FILES
    // =====================================

    public static int getVaultFileCount(
            Context context
    ) throws IOException {

        return getVaultFiles(context).length;
    }
}
