package com.moez.sentrix;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

public class SentrixApplication extends Application {

    private static final String PREFS =
            "sentrix_appearance";

    private static final String DARK_MODE =
            "dark_mode";

    @Override
    public void onCreate() {

        super.onCreate();

        applyTheme(isDarkMode(this));
    }

    public static boolean isDarkMode(Context context) {

        SharedPreferences preferences =
                context.getSharedPreferences(
                        PREFS,
                        Context.MODE_PRIVATE
                );

        return preferences.getBoolean(
                DARK_MODE,
                true
        );
    }

    public static void setDarkMode(
            Context context,
            boolean enabled
    ) {

        context.getSharedPreferences(
                        PREFS,
                        Context.MODE_PRIVATE
                )
                .edit()
                .putBoolean(DARK_MODE, enabled)
                .apply();

        applyTheme(enabled);
    }

    public static void toggleTheme(Context context) {

        setDarkMode(
                context,
                !isDarkMode(context)
        );
    }

    private static void applyTheme(boolean dark) {

        AppCompatDelegate.setDefaultNightMode(

                dark

                        ? AppCompatDelegate.MODE_NIGHT_YES

                        : AppCompatDelegate.MODE_NIGHT_NO
        );
    }
}
