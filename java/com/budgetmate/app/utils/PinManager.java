package com.budgetmate.app.utils;

import android.content.Context;
import android.content.SharedPreferences;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public class PinManager {

    private static final String PREFS_NAME   = "budgetmate_secure_prefs";
    private static final String KEY_PIN_HASH  = "pin_hash";
    private static final String KEY_HAS_PIN   = "has_pin";
    private static final String KEY_USER_NAME = "user_name";
    private static final String KEY_USER_EMAIL= "user_email";
    private static final String KEY_USERNAME   = "username";
    private static final String KEY_IS_LOGGED_IN = "is_logged_in";
    private static final String KEY_CURRENCY  = "currency_symbol";
    private static final String KEY_NOTIF_BUDGET = "notif_budget_alerts";
    private static final String KEY_DARK_MODE    = "dark_mode";
    private static final String KEY_SAVED_ACCOUNTS = "saved_accounts";

    private final SharedPreferences prefs;

    public PinManager(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    // PIN
    // PIN — stored per account email so each account has their own PIN
    public void savePin(String pin) {
        String email = getUserEmail();
        prefs.edit()
            .putString(KEY_PIN_HASH + "_" + email, hashPin(pin))
            .putBoolean(KEY_HAS_PIN + "_" + email, true)
            .apply();
    }
    /** Get the stored hash directly (for syncing to Firestore) */
    public String getPinHash() {
        String email = getUserEmail();
        String hash = prefs.getString(KEY_PIN_HASH + "_" + email, null);
        if (hash == null) hash = prefs.getString(KEY_PIN_HASH, "");
        return hash;
    }
    /** Restore PIN hash directly from Firestore without re-hashing */
    public void restorePinHash(String hash) {
        String email = getUserEmail();
        prefs.edit()
            .putString(KEY_PIN_HASH + "_" + email, hash)
            .putBoolean(KEY_HAS_PIN + "_" + email, true)
            .commit(); // commit() is synchronous — ensures hasPin() reads the correct value immediately
    }
    public boolean verifyPin(String pin) {
        String email = getUserEmail();
        String storedHash = prefs.getString(KEY_PIN_HASH + "_" + email, null);
        // Fall back to global key for existing accounts before this change
        if (storedHash == null) storedHash = prefs.getString(KEY_PIN_HASH, "");
        return storedHash.equals(hashPin(pin));
    }
    public boolean hasPin() {
        String email = getUserEmail();
        // Check per-account key first, fall back to global key
        if (prefs.getBoolean(KEY_HAS_PIN + "_" + email, false)) return true;
        return prefs.getBoolean(KEY_HAS_PIN, false);
    }
    public boolean hasPinForEmail(String email) {
        return prefs.getBoolean(KEY_HAS_PIN + "_" + email, false);
    }

    // Session
    public void setLoggedIn(boolean v) { prefs.edit().putBoolean(KEY_IS_LOGGED_IN, v).apply(); }
    public boolean isLoggedIn()         { return prefs.getBoolean(KEY_IS_LOGGED_IN, false); }
    public void logout()                { prefs.edit().putBoolean(KEY_IS_LOGGED_IN, false).apply(); }

    // User info
    public void saveUserName(String name)     { prefs.edit().putString(KEY_USER_NAME, name).apply(); }
    public String getUserName()               { return prefs.getString(KEY_USER_NAME, "User"); }
    public void saveUserEmail(String email)   { prefs.edit().putString(KEY_USER_EMAIL, email).apply(); }
    public String getUserEmail()              { return prefs.getString(KEY_USER_EMAIL, ""); }
    public void saveUsername(String username) {
        String email = getUserEmail();
        prefs.edit().putString(KEY_USERNAME + "_" + email, username).apply();
        // Also save to global key for backward compatibility
        prefs.edit().putString(KEY_USERNAME, username).apply();
    }
    public String getUsername() {
        String email = getUserEmail();
        // Check per-account key first, fall back to global
        String perAccount = prefs.getString(KEY_USERNAME + "_" + email, null);
        if (perAccount != null && !perAccount.isEmpty()) return perAccount;
        return prefs.getString(KEY_USERNAME, "");
    }

    // Settings
    public void setCurrency(String symbol)       { prefs.edit().putString(KEY_CURRENCY, symbol).apply(); }
    public String getCurrency()                   { return prefs.getString(KEY_CURRENCY, "₱"); }
    public void setBudgetNotifications(boolean v){ prefs.edit().putBoolean(KEY_NOTIF_BUDGET, v).apply(); }
    public boolean getBudgetNotifications()       { return prefs.getBoolean(KEY_NOTIF_BUDGET, true); }

    public void setDarkMode(boolean v)            { prefs.edit().putBoolean(KEY_DARK_MODE, v).apply(); }
    public boolean isDarkMode()                   {
        if (!prefs.contains(KEY_DARK_MODE)) return false;
        return prefs.getBoolean(KEY_DARK_MODE, false);
    }
    public boolean hasLightModeDefaultBeenApplied() { return prefs.getBoolean("light_mode_default_v1", false); }
    public void markLightModeDefaultApplied()        { prefs.edit().putBoolean("light_mode_default_v1", true).apply(); }

    // Saved accounts (for account switcher)
    public void addSavedAccount(String email) {
        java.util.Set<String> accounts = getSavedAccounts();
        accounts.add(email);
        prefs.edit().putStringSet(KEY_SAVED_ACCOUNTS, accounts).apply();
    }
    public void removeSavedAccount(String email) {
        java.util.Set<String> accounts = getSavedAccounts();
        accounts.remove(email);
        prefs.edit().putStringSet(KEY_SAVED_ACCOUNTS, accounts).apply();
    }
    public java.util.Set<String> getSavedAccounts() {
        return new java.util.HashSet<>(prefs.getStringSet(KEY_SAVED_ACCOUNTS, new java.util.HashSet<>()));
    }
    public void clearAllSavedAccounts() {
        prefs.edit().remove(KEY_SAVED_ACCOUNTS).apply();
    }
    public void clearPin() {
        String email = getUserEmail();
        prefs.edit()
            .remove(KEY_PIN_HASH + "_" + email)
            .putBoolean(KEY_HAS_PIN + "_" + email, false)
            .apply();
    }

    private String hashPin(String pin) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(pin.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) { return pin; }
    }
}