package com.budgetmate.app.utils;

import android.content.Context;
import android.content.SharedPreferences;
import com.budgetmate.app.R;

public class BadgeManager {

    public static final int BADGE_BRONZE  = 0;   // 1  completed goal
    public static final int BADGE_SILVER  = 1;   // 3  completed goals
    public static final int BADGE_GOLD    = 2;   // 5  completed goals
    public static final int BADGE_MASTER  = 3;   // 10 completed goals

    public static final int[]    BADGE_THRESHOLDS  = {1, 3, 5, 10};
    public static final String[] BADGE_NAMES       = {"Bronze Saver", "Silver Strategist", "Gold Guardian", "Finance Master"};
    public static final String[] BADGE_DESCRIPTIONS = {
            "Complete your first saving goal",
            "Complete 3 saving goals",
            "Complete 5 saving goals",
            "Complete 10 saving goals"
    };
    public static final int[] BADGE_IMAGES = {
            R.drawable.badge_bronze,
            R.drawable.badge_silver,
            R.drawable.badge_gold,
            R.drawable.badge_master
    };

    private static final String PREFS = "badge_prefs";
    private static final String KEY_EARNED_PREFIX = "badge_earned_";
    private static final String KEY_EARNED_DATE_PREFIX = "badge_date_";

    private final SharedPreferences prefs;

    public BadgeManager(Context context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public boolean isBadgeEarned(int badgeIndex) {
        return prefs.getBoolean(KEY_EARNED_PREFIX + badgeIndex, false);
    }

    public long getBadgeEarnedDate(int badgeIndex) {
        return prefs.getLong(KEY_EARNED_DATE_PREFIX + badgeIndex, 0);
    }

    private void markBadgeEarned(int badgeIndex) {
        prefs.edit()
                .putBoolean(KEY_EARNED_PREFIX + badgeIndex, true)
                .putLong(KEY_EARNED_DATE_PREFIX + badgeIndex, System.currentTimeMillis())
                .apply();
    }

    /**
     * Call after a goal is completed. Returns the index of a newly unlocked badge,
     * or -1 if no new badge was earned.
     */
    public int checkAndAwardBadge(int completedCount) {
        for (int i = BADGE_THRESHOLDS.length - 1; i >= 0; i--) {
            if (completedCount >= BADGE_THRESHOLDS[i] && !isBadgeEarned(i)) {
                markBadgeEarned(i);
                return i;
            }
        }
        return -1;
    }

    /** Returns the index of the highest badge earned, or -1 if none. */
    public int getHighestEarnedBadge() {
        for (int i = BADGE_THRESHOLDS.length - 1; i >= 0; i--) {
            if (isBadgeEarned(i)) return i;
        }
        return -1;
    }

    /**
     * Re-evaluates all badges based on current qualifying count.
     * Awards badges that should be earned, removes ones that shouldn't be.
     * Called when the achievements screen loads to ensure consistency.
     */
    public void reEvaluateBadges(int qualifyingCount) {
        SharedPreferences.Editor editor = prefs.edit();
        for (int i = 0; i < BADGE_THRESHOLDS.length; i++) {
            boolean shouldBeEarned = qualifyingCount >= BADGE_THRESHOLDS[i];
            boolean alreadyEarned  = isBadgeEarned(i);
            if (shouldBeEarned && !alreadyEarned) {
                // Award badge — set earned date to now
                editor.putBoolean(KEY_EARNED_PREFIX + i, true);
                editor.putLong(KEY_EARNED_DATE_PREFIX + i, System.currentTimeMillis());
            } else if (!shouldBeEarned && alreadyEarned) {
                // Remove badge — was incorrectly awarded (e.g. from old <1000 threshold)
                editor.putBoolean(KEY_EARNED_PREFIX + i, false);
                editor.remove(KEY_EARNED_DATE_PREFIX + i);
            }
        }
        editor.apply();
    }

    /** Wipe all earned badge data — called on Reset All Data. */
    public void clearAll() {
        SharedPreferences.Editor editor = prefs.edit();
        for (int i = 0; i < BADGE_THRESHOLDS.length; i++) {
            editor.remove(KEY_EARNED_PREFIX + i);
            editor.remove(KEY_EARNED_DATE_PREFIX + i);
        }
        editor.apply();
    }

    /** Goals needed to reach the next badge tier, or 0 if all earned. */
    public int goalsUntilNextBadge(int completedCount) {
        for (int threshold : BADGE_THRESHOLDS) {
            if (completedCount < threshold) return threshold - completedCount;
        }
        return 0;
    }
}
