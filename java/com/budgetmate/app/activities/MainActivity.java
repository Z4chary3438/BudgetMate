package com.budgetmate.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.animation.ObjectAnimator;
import android.graphics.Color;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;
import com.budgetmate.app.R;
import com.budgetmate.app.databinding.ActivityMainBinding;
import com.budgetmate.app.utils.BadgeManager;
import com.budgetmate.app.utils.PinManager;
import com.google.firebase.auth.FirebaseAuth;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private NavController navController;
    private boolean fabMenuOpen = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        NavHostFragment navHostFragment = (NavHostFragment)
                getSupportFragmentManager().findFragmentById(R.id.nav_host_fragment);
        if (navHostFragment == null) return;
        navController = navHostFragment.getNavController();

        NavigationUI.setupWithNavController(binding.bottomNavView, navController);

        // Hide bottom nav on profile, achievements, settings
        navController.addOnDestinationChangedListener((ctrl, dest, args) -> {
            int id = dest.getId();
            boolean hide = id == R.id.profileFragment
                        || id == R.id.achievementsFragment
                        || id == R.id.settingsFragment;
            binding.bottomNavContainer.setVisibility(hide ? View.GONE : View.VISIBLE);
            // Adjust fragment host margin so content isn't hidden behind nav
            int marginPx = hide ? 0 : Math.round(62 * getResources().getDisplayMetrics().density);
            android.view.ViewGroup.MarginLayoutParams lp =
                (android.view.ViewGroup.MarginLayoutParams)
                    binding.navHostFragment.getLayoutParams();
            lp.bottomMargin = marginPx;
            binding.navHostFragment.setLayoutParams(lp);
        });

        // Post so setupNavPill runs after NavigationUI finishes setting its own tint lists
        binding.bottomNavView.post(this::setupNavPill);

        binding.bottomNavView.setOnItemSelectedListener(item -> {
            int destId = item.getItemId();
            closeFabMenu();
            if (navController.getCurrentDestination() != null
                    && navController.getCurrentDestination().getId() == destId) return true;

            NavOptions options = new NavOptions.Builder()
                    .setLaunchSingleTop(true).setPopUpTo(R.id.dashboardFragment, false).build();
            NavOptions homeOptions = new NavOptions.Builder()
                    .setLaunchSingleTop(true).setPopUpTo(R.id.dashboardFragment, true).build();
            navController.navigate(destId, null,
                    destId == R.id.dashboardFragment ? homeOptions : options);
            return true;
        });

        binding.navigationView.setNavigationItemSelectedListener(item -> {
            binding.drawerLayout.closeDrawers();
            closeFabMenu();
            if (item.getItemId() == R.id.nav_logout) {
                logout();
            } else if (item.getItemId() == R.id.nav_about) {
                binding.bottomNavContainer.setVisibility(View.GONE);
                getSupportFragmentManager().beginTransaction()
                    .replace(R.id.nav_host_fragment, new AboutUsFragment())
                    .addToBackStack("about_us")
                    .commit();
                getSupportFragmentManager().addOnBackStackChangedListener(() -> {
                    if (getSupportFragmentManager().getBackStackEntryCount() == 0) {
                        binding.bottomNavContainer.setVisibility(View.VISIBLE);
                    }
                });
            } else {
                try {
                    navController.navigate(item.getItemId(), null,
                            new NavOptions.Builder()
                                    .setLaunchSingleTop(true)
                                    .setPopUpTo(R.id.dashboardFragment, false)
                                    .build());
                } catch (Exception ignored) {}
            }
            return true;
        });

        // FAB main toggle
        binding.fabMain.setOnClickListener(v -> {
            if (fabMenuOpen) closeFabMenu(); else openFabMenu();
        });

        // Close on backdrop tap
        binding.fabBackdrop.setOnClickListener(v -> closeFabMenu());

        // FAB mini actions
        binding.fabIncome.setOnClickListener(v -> {
            closeFabMenu();
            navigateToAddTransaction("income");
        });

        binding.fabExpense.setOnClickListener(v -> {
            closeFabMenu();
            navigateToAddTransaction("expense");
        });

        binding.fabBudget.setOnClickListener(v -> {
            closeFabMenu();
            navigateThenTrigger(R.id.budgetFragment, () -> {
                Fragment f = getCurrentFragment();
                if (f instanceof BudgetFragment) ((BudgetFragment) f).openAddBudgetDialog();
            });
        });

        binding.fabGoal.setOnClickListener(v -> {
            closeFabMenu();
            navigateThenTrigger(R.id.savingGoalsFragment, () -> {
                Fragment f = getCurrentFragment();
                if (f instanceof SavingGoalsFragment) ((SavingGoalsFragment) f).openAddGoalDialog();
            });
        });
    }

    private void navigateToAddTransaction(String type) {
        android.os.Bundle args = new android.os.Bundle();
        args.putString("type", type);
        navController.navigate(R.id.addTransactionFragment, args,
                new NavOptions.Builder()
                        .setLaunchSingleTop(true)
                        .setPopUpTo(R.id.dashboardFragment, false)
                        .build());
    }

    private void navigateThenTrigger(int destId, Runnable action) {
        if (navController.getCurrentDestination() != null
                && navController.getCurrentDestination().getId() == destId) {
            action.run();
        } else {
            navController.navigate(destId, null,
                    new NavOptions.Builder()
                            .setLaunchSingleTop(true)
                            .setPopUpTo(R.id.dashboardFragment, false)
                            .build());
            // Give the fragment time to attach
            new Handler(Looper.getMainLooper()).postDelayed(action, 350);
        }
    }

    private Fragment getCurrentFragment() {
        NavHostFragment navHostFragment = (NavHostFragment)
                getSupportFragmentManager().findFragmentById(R.id.nav_host_fragment);
        if (navHostFragment == null) return null;
        java.util.List<Fragment> frags = navHostFragment.getChildFragmentManager().getFragments();
        return frags.isEmpty() ? null : frags.get(0);
    }

    private void openFabMenu() {
        fabMenuOpen = true;
        binding.fabBackdrop.setVisibility(View.VISIBLE);
        binding.fabMenu.setVisibility(View.VISIBLE);
        binding.fabMenu.setAlpha(0f);
        binding.fabMenu.setTranslationY(40f);
        binding.fabMenu.animate().alpha(1f).translationY(0f)
                .setDuration(220).setInterpolator(new OvershootInterpolator(1.2f)).start();
        binding.fabMain.animate().rotation(45f).setDuration(200).start();
    }

    private void closeFabMenu() {
        if (!fabMenuOpen) return;
        fabMenuOpen = false;
        binding.fabMenu.animate().alpha(0f).translationY(30f).setDuration(180).withEndAction(() -> {
            binding.fabMenu.setVisibility(View.GONE);
            binding.fabBackdrop.setVisibility(View.GONE);
        }).start();
        binding.fabMain.animate().rotation(0f).setDuration(180).start();
    }

    public void openDrawer() {
        refreshNavBadges();
        binding.drawerLayout.openDrawer(binding.navigationView);
    }

    // ─── Sliding pill nav ─────────────────────────────────────────────────────

    private static final int[] NAV_DEST_IDS = {
        R.id.dashboardFragment,
        R.id.transactionsFragment,
        R.id.budgetFragment,
        R.id.savingGoalsFragment,
        R.id.summaryFragment
    };

    private void setupNavPill() {
        final View pill = binding.navPill;

        // Kill Material3 elevation shadow
        binding.bottomNavView.setElevation(0f);
        androidx.core.view.ViewCompat.setElevation(binding.bottomNavView, 0f);

        // GlobalLayoutListener guarantees real width — post{} can still return 0
        binding.bottomNavView.getViewTreeObserver().addOnGlobalLayoutListener(
            new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
                @Override public void onGlobalLayout() {
                    binding.bottomNavView.getViewTreeObserver()
                            .removeOnGlobalLayoutListener(this);

                    int navWidth = binding.bottomNavView.getWidth();
                    if (navWidth == 0) return;

                    int tabWidth  = navWidth / NAV_DEST_IDS.length;

                    // Only set width — height is match_parent in XML, fills full nav slot
                    android.view.ViewGroup.LayoutParams lp = pill.getLayoutParams();
                    lp.width = tabWidth;
                    pill.setLayoutParams(lp);

                    // Snap to currently selected tab — handles activity recreate on theme switch
                    int currentDest = navController.getCurrentDestination() != null
                            ? navController.getCurrentDestination().getId() : NAV_DEST_IDS[0];
                    int initialIndex = 0;
                    for (int i = 0; i < NAV_DEST_IDS.length; i++) {
                        if (NAV_DEST_IDS[i] == currentDest) { initialIndex = i; break; }
                    }
                    pill.setTranslationX((float) initialIndex * tabWidth);
                    updateNavTints(initialIndex);

                    // Slide pill on every destination change
                    navController.addOnDestinationChangedListener((ctrl, dest, args) -> {
                        for (int i = 0; i < NAV_DEST_IDS.length; i++) {
                            if (NAV_DEST_IDS[i] == dest.getId()) {
                                ObjectAnimator anim = ObjectAnimator.ofFloat(
                                        pill, "translationX",
                                        pill.getTranslationX(), (float) i * tabWidth);
                                anim.setDuration(300);
                                anim.setInterpolator(
                                        new android.view.animation.DecelerateInterpolator(1.5f));
                                anim.start();
                                updateNavTints(i);
                                break;
                            }
                        }
                    });
                }
            });
    }

    private void updateNavTints(int selectedIndex) {
        boolean isNight = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;

        // Underline style — selected item uses green, unselected uses muted
        int selectedColor = isNight
                ? Color.parseColor("#00E5A0")
                : Color.parseColor("#2EAA5E");
        int mutedColor    = isNight
                ? Color.parseColor("#6B7A99")
                : Color.parseColor("#6B8C7A");

        int[][] states = {
            new int[]{ android.R.attr.state_checked },
            new int[]{ -android.R.attr.state_checked }
        };
        int[] iconColors = { selectedColor, mutedColor };
        int[] textColors = { selectedColor, mutedColor };

        android.content.res.ColorStateList iconCsl =
                new android.content.res.ColorStateList(states, iconColors);
        android.content.res.ColorStateList textCsl =
                new android.content.res.ColorStateList(states, textColors);

        binding.bottomNavView.post(() ->
            binding.bottomNavView.post(() -> {
                binding.bottomNavView.setItemIconTintList(iconCsl);
                binding.bottomNavView.setItemTextColor(textCsl);
            })
        );
    }

    private void refreshNavBadges() {
        View header = binding.navigationView.getHeaderView(0);
        if (header == null) return;

        // Populate name and email from Firebase Auth
        com.google.firebase.auth.FirebaseUser user =
                com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            android.widget.TextView tvName  = header.findViewById(R.id.tvNavUserName);
            android.widget.TextView tvEmail = header.findViewById(R.id.tvNavUserEmail);
            // Show username if set, fall back to display name
            String username = new com.budgetmate.app.utils.PinManager(this).getUsername();
            String displayName = !username.isEmpty() ? username
                    : (user.getDisplayName() != null && !user.getDisplayName().isEmpty()
                       ? user.getDisplayName() : "User");
            if (tvName  != null) tvName.setText(displayName);
            if (tvEmail != null) tvEmail.setText(user.getEmail() != null ? user.getEmail() : "");
        }

        BadgeManager bm = new BadgeManager(this);
        LinearLayout layoutBadges = header.findViewById(R.id.layoutNavBadges);
        ImageView[] ivBadges = {
                header.findViewById(R.id.ivNavBadgeBronze),
                header.findViewById(R.id.ivNavBadgeSilver),
                header.findViewById(R.id.ivNavBadgeGold),
                header.findViewById(R.id.ivNavBadgeMaster)
        };

        boolean anyEarned = false;
        for (int i = 0; i < 4; i++) {
            if (bm.isBadgeEarned(i)) {
                ivBadges[i].setAlpha(1f);
                anyEarned = true;
            } else {
                ivBadges[i].setAlpha(0.25f);
            }
        }
        layoutBadges.setVisibility(anyEarned ? View.VISIBLE : View.GONE);
    }

    private void logout() {
        new androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Log Out")
            .setMessage("Are you sure you want to log out?")
            .setPositiveButton("Log Out", (d, w) -> {
                FirebaseAuth.getInstance().signOut();
                new PinManager(this).logout();
                com.budgetmate.app.repositories.SavingGoalRepository.reset();
                startActivity(new Intent(this, LoginActivity.class));
                finish();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    @Override
    public void onBackPressed() {
        if (fabMenuOpen) { closeFabMenu(); return; }
        if (navController != null && navController.getCurrentDestination() != null
                && navController.getCurrentDestination().getId() != R.id.dashboardFragment) {
            navController.navigate(R.id.dashboardFragment, null,
                    new NavOptions.Builder().setLaunchSingleTop(true)
                            .setPopUpTo(R.id.dashboardFragment, true).build());
        } else {
            super.onBackPressed();
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        return navController != null && navController.navigateUp() || super.onSupportNavigateUp();
    }
}