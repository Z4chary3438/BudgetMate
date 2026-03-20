package com.budgetmate.app;

import android.app.Application;
import androidx.appcompat.app.AppCompatDelegate;
import com.budgetmate.app.utils.PinManager;
import com.google.firebase.auth.FirebaseAuth;

public class BudgetMateApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        PinManager pinManager = new PinManager(this);

        // If no Firebase user is logged in, this is a fresh install or reinstall
        // Clear all saved accounts so stale ones don't show up in the switcher
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            pinManager.clearAllSavedAccounts();
        }

        // Migration: reset dark mode to light for existing installs that had dark as default
        if (!pinManager.hasLightModeDefaultBeenApplied()) {
            pinManager.setDarkMode(false);
            pinManager.markLightModeDefaultApplied();
        }
        AppCompatDelegate.setDefaultNightMode(
                pinManager.isDarkMode()
                        ? AppCompatDelegate.MODE_NIGHT_YES
                        : AppCompatDelegate.MODE_NIGHT_NO);
    }
}
