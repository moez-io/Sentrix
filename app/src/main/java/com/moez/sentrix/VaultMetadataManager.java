package com.moez.sentrix;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

import java.nio.charset.StandardCharsets;

import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.KeyStore;

import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public final class VaultMetadataManager {

    private VaultMetadataManager() {
    }

    // SECURITY CONFIGURATION

    private static final String KEYSTORE =
            "AndroidKeyStore";

    private static final String KEY_ALIAS =
            "sentrix_vault_metadata_key_v1";

    private static final String METADATA_FOLDER =
            "sentrix_vault_metadata";

    private static final String TRANSFORMATION =
            "AES/GCM/NoPadding";

    private static final int MAX_METADATA_SIZE =
            16 * 1024;

    private static final int IV_SIZE = 12;

    private static final int TAG_SIZE = 128;

    // Existing vault format:
    // 5-byte header + 12-byte IV + 16-byte tag.

    private static final int VAULT_OVERHEAD = 33;

    private static final byte[] HEADER = {
            'S', 'M', 'E', 'T', 1
    };

    // =====================================
    // METADATA MODEL
    // =====================================

    public static final class Metadata {

        public final String originalName;

        public final String encryptedName;

        public final String mimeType;

        public final long originalSize;

        public final long encryptedSize;

        public final long encryptionDate;

        private Metadata(
                String originalName,
                String encryptedName,
                String mimeType,
                long originalSize,
                long encryptedSize,
                long encryptionDate
        ) {

            this.originalName = originalName;

            this.encryptedName = encryptedName;

            this.mimeType = mimeType;

            this.originalSize = originalSize;

            this.encryptedSize = encryptedSize;

            this.encryptionDate = encryptionDate;
        }
    }

    // =====================================
    // METADATA ENCRYPTION KEY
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
                        "Invalid metadata encryption key."
                );
            }

            return (SecretKey) key;
        }

        if (!createIfMissing) {

            throw new GeneralSecurityException(
                    "Metadata encryption key is unavailable."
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

                        .setKeySize(256)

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
    // PRIVATE METADATA DIRECTORY
    // =====================================

    private static File getMetadataDirectory(
            Context context
    ) throws IOException {

        File directory = new File(

                context.getNoBackupFilesDir(),

                METADATA_FOLDER
        );

        if (!directory.exists()
                && !directory.mkdirs()
                && !directory.isDirectory()) {

            throw new IOException(
                    "Unable to create metadata storage."
            );
        }

        if (!directory.isDirectory()) {

            throw new IOException(
                    "Invalid metadata directory."
            );
        }

        return directory;
    }

    // =====================================
    // VALIDATE VAULT FILE REFERENCE
    // =====================================

    private static File validateFile(
            Context context,
            File file,
            boolean mustExist
    ) throws IOException {

        if (file == null) {

            throw new IOException(
                    "No vault file selected."
            );
        }

        File directory =
                VaultEncryptionManager
                        .getVaultDirectory(context)
                        .getCanonicalFile();

        File checkedFile =
                file.getCanonicalFile();

        if (!directory.equals(
                checkedFile.getParentFile())

                || !checkedFile.getName().matches(
                "vault_[A-Za-z0-9_-]+\\.svx"
        )) {

            throw new IOException(
                    "Invalid vault file reference."
            );
        }

        if (mustExist && !checkedFile.isFile()) {

            throw new IOException(
                    "Vault file is unavailable."
            );
        }

        return checkedFile;
    }

    // =====================================
    // METADATA FILE LOCATION
    // =====================================

    private static File getMetadataFile(
            Context context,
            File encryptedFile
    ) throws IOException {

        return new File(

                getMetadataDirectory(context),

                encryptedFile.getName() + ".meta"
        );
    }

    // =====================================
    // READ ORIGINAL FILE NAME
    // =====================================

    private static String getOriginalName(
            Context context,
            Uri uri
    ) {

        String name = "Recovered file";

        try (Cursor cursor =
                     context.getContentResolver().query(

                             uri,

                             new String[]{
                                     OpenableColumns.DISPLAY_NAME
                             },

                             null,

                             null,

                             null
                     )) {

            if (cursor != null
                    && cursor.moveToFirst()) {

                int index = cursor.getColumnIndex(
                        OpenableColumns.DISPLAY_NAME
                );

                if (index >= 0) {

                    String value =
                            cursor.getString(index);

                    if (value != null
                            && !value.trim().isEmpty()) {

                        name = value;
                    }
                }
            }

        } catch (RuntimeException ignored) {
        }

        return sanitizeName(name);
    }

    // =====================================
    // SAFE FILE NAME
    // =====================================

    private static String sanitizeName(String name) {

        if (name == null) {

            return "Recovered file";
        }

        String cleaned = name

                .replaceAll(
                        "[\\p{Cntrl}\\p{Cf}]",
                        ""
                )

                .replace('/', '_')

                .replace('\\', '_')

                .trim();

        if (cleaned.isEmpty()
                || cleaned.equals(".")
                || cleaned.equals("..")) {

            return "Recovered file";
        }

        if (cleaned.length() > 200) {

            cleaned = cleaned.substring(0, 200);
        }

        return cleaned;
    }

    // =====================================
    // DETECT MIME TYPE
    // =====================================

    private static String getMimeType(
            Context context,
            Uri uri
    ) {

        try {

            String type =
                    context.getContentResolver()
                            .getType(uri);

            if (type != null

                    && type.length() <= 150

                    && type.matches(
                    "[A-Za-z0-9!#$&^_.+\\-]+/"
                            + "[A-Za-z0-9!#$&^_.+\\-]+"
            )) {

                return type;
            }

        } catch (RuntimeException ignored) {
        }

        return "application/octet-stream";
    }

    // =====================================
    // SAVE ENCRYPTED METADATA
    // =====================================

    public static synchronized Metadata saveMetadata(
            Context context,
            File encryptedFile,
            Uri originalUri
    ) throws IOException, GeneralSecurityException {

        File file = validateFile(

                context,

                encryptedFile,

                true
        );

        if (originalUri == null) {

            throw new IOException(
                    "Original file reference is missing."
            );
        }

        long encryptedSize = file.length();

        if (encryptedSize < VAULT_OVERHEAD

                || encryptedSize >
                VaultEncryptionManager.MAX_FILE_SIZE
                        + VAULT_OVERHEAD) {

            throw new IOException(
                    "Invalid encrypted file size."
            );
        }

        long originalSize =
                encryptedSize - VAULT_OVERHEAD;

        long encryptionDate =
                file.lastModified();

        if (encryptionDate <= 0) {

            encryptionDate =
                    System.currentTimeMillis();
        }

        Metadata metadata = new Metadata(

                getOriginalName(
                        context,
                        originalUri
                ),

                file.getName(),

                getMimeType(
                        context,
                        originalUri
                ),

                originalSize,

                encryptedSize,

                encryptionDate
        );

        byte[] plainData = null;

        try {

            JSONObject json = new JSONObject();

            json.put(
                    "originalName",
                    metadata.originalName
            );

            json.put(
                    "encryptedName",
                    metadata.encryptedName
            );

            json.put(
                    "mimeType",
                    metadata.mimeType
            );

            json.put(
                    "originalSize",
                    metadata.originalSize
            );

            json.put(
                    "encryptedSize",
                    metadata.encryptedSize
            );

            json.put(
                    "encryptionDate",
                    metadata.encryptionDate
            );

            plainData =
                    json.toString().getBytes(
                            StandardCharsets.UTF_8
                    );

            // Encrypt metadata.

            Cipher cipher =
                    Cipher.getInstance(
                            TRANSFORMATION
                    );

            cipher.init(

                    Cipher.ENCRYPT_MODE,

                    getKey(true)
            );

            byte[] iv = cipher.getIV();

            if (iv == null
                    || iv.length != IV_SIZE) {

                throw new GeneralSecurityException(
                        "Unexpected metadata IV."
                );
            }

            // Bind metadata to its vault filename.

            cipher.updateAAD(HEADER);

            cipher.updateAAD(

                    file.getName().getBytes(
                            StandardCharsets.UTF_8
                    )
            );

            byte[] encryptedData =
                    cipher.doFinal(plainData);

            // Atomic storage protects against
            // incomplete metadata writes.

            AtomicFile atomicFile =
                    new AtomicFile(
                            getMetadataFile(
                                    context,
                                    file
                            )
                    );

            FileOutputStream output = null;

            try {

                output = atomicFile.startWrite();

                output.write(HEADER);

                output.write(iv);

                output.write(encryptedData);

                atomicFile.finishWrite(output);

            } catch (IOException
                     | RuntimeException exception) {

                if (output != null) {

                    atomicFile.failWrite(output);
                }

                throw exception;
            }

            return metadata;

        } catch (JSONException exception) {

            throw new IOException(
                    "Unable to create vault metadata.",
                    exception
            );

        } finally {

            if (plainData != null) {

                Arrays.fill(
                        plainData,
                        (byte) 0
                );
            }
        }
    }

    // =====================================
    // READ AND DECRYPT METADATA
    // =====================================

    public static synchronized Metadata readMetadata(
            Context context,
            File encryptedFile
    ) throws IOException, GeneralSecurityException {

        File file = validateFile(

                context,

                encryptedFile,

                true
        );

        File metadataFile =
                getMetadataFile(context, file);

        File backupFile = new File(

                metadataFile.getPath() + ".bak"
        );

        // Missing metadata is not the same
        // as corrupted metadata.

        if (!metadataFile.exists()
                && !backupFile.exists()) {

            return null;
        }

        AtomicFile atomicFile =
                new AtomicFile(metadataFile);

        byte[] storedData;

        try (
                FileInputStream input =
                        atomicFile.openRead();

                ByteArrayOutputStream output =
                        new ByteArrayOutputStream()
        ) {

            byte[] buffer = new byte[1024];

            int bytesRead;

            int total = 0;

            while ((bytesRead =
                    input.read(buffer)) != -1) {

                total += bytesRead;

                if (total > MAX_METADATA_SIZE) {

                    throw new IOException(
                            "Metadata exceeds supported size."
                    );
                }

                output.write(
                        buffer,
                        0,
                        bytesRead
                );
            }

            storedData = output.toByteArray();
        }

        int minimumSize =
                HEADER.length
                        + IV_SIZE
                        + TAG_SIZE / 8;

        if (storedData.length < minimumSize) {

            throw new IOException(
                    "Invalid metadata file."
            );
        }

        byte[] header =
                Arrays.copyOfRange(

                        storedData,

                        0,

                        HEADER.length
                );

        if (!Arrays.equals(header, HEADER)) {

            throw new IOException(
                    "Unsupported metadata format."
            );
        }

        byte[] iv =
                Arrays.copyOfRange(

                        storedData,

                        HEADER.length,

                        HEADER.length + IV_SIZE
                );

        byte[] encryptedData =
                Arrays.copyOfRange(

                        storedData,

                        HEADER.length + IV_SIZE,

                        storedData.length
                );

        Cipher cipher =
                Cipher.getInstance(
                        TRANSFORMATION
                );

        cipher.init(

                Cipher.DECRYPT_MODE,

                getKey(false),

                new GCMParameterSpec(
                        TAG_SIZE,
                        iv
                )
        );

        cipher.updateAAD(header);

        cipher.updateAAD(

                file.getName().getBytes(
                        StandardCharsets.UTF_8
                )
        );

        // Authentication must succeed before
        // metadata is returned.

        byte[] plainData =
                cipher.doFinal(encryptedData);

        try {

            JSONObject json = new JSONObject(

                    new String(
                            plainData,
                            StandardCharsets.UTF_8
                    )
            );

            String encryptedName =
                    json.getString("encryptedName");

            long originalSize =
                    json.getLong("originalSize");

            long encryptedSize =
                    json.getLong("encryptedSize");

            if (!file.getName().equals(
                    encryptedName)

                    || encryptedSize != file.length()

                    || originalSize < 0

                    || originalSize >
                    VaultEncryptionManager.MAX_FILE_SIZE

                    || encryptedSize !=
                    originalSize + VAULT_OVERHEAD) {

                throw new IOException(
                        "Metadata does not match vault file."
                );
            }

            return new Metadata(

                    sanitizeName(
                            json.getString("originalName")
                    ),

                    encryptedName,

                    json.getString("mimeType"),

                    originalSize,

                    encryptedSize,

                    json.getLong("encryptionDate")
            );

        } catch (JSONException exception) {

            throw new IOException(
                    "Unable to read vault metadata.",
                    exception
            );

        } finally {

            Arrays.fill(
                    plainData,
                    (byte) 0
            );
        }
    }

    // =====================================
    // DELETE METADATA
    // =====================================

    public static synchronized void deleteMetadata(
            Context context,
            File encryptedFile
    ) throws IOException {

        File file = validateFile(

                context,

                encryptedFile,

                false
        );

        // Do not delete metadata while
        // the corresponding vault file exists.

        if (file.exists()) {

            throw new IOException(
                    "Delete the vault file first."
            );
        }

        AtomicFile atomicFile =
                new AtomicFile(

                        getMetadataFile(
                                context,
                                file
                        )
                );

        atomicFile.delete();
    }

    // =====================================
    // CLEANUP ORPHAN METADATA
    // =====================================

    public static synchronized void cleanupMetadata(
            Context context
    ) throws IOException {

        File metadataDirectory =
                getMetadataDirectory(context);

        File vaultDirectory =
                VaultEncryptionManager
                        .getVaultDirectory(context);

        File[] metadataFiles =
                metadataDirectory.listFiles();

        if (metadataFiles == null) {

            throw new IOException(
                    "Unable to read metadata directory."
            );
        }

        for (File metadataFile : metadataFiles) {

            String name = metadataFile.getName();

            if (!name.matches(

                    "vault_[A-Za-z0-9_-]+"
                            + "\\.svx\\.meta"
                            + "(\\.bak|\\.new)?"

            )) {

                continue;
            }

            int position =
                    name.indexOf(".meta");

            String encryptedName =
                    name.substring(
                            0,
                            position
                    );

            File encryptedFile = new File(

                    vaultDirectory,

                    encryptedName
            );

            if (!encryptedFile.exists()) {

                AtomicFile atomicFile =
                        new AtomicFile(

                                getMetadataFile(
                                        context,
                                        encryptedFile
                                )
                        );

                atomicFile.delete();
            }
        }
    }
}
