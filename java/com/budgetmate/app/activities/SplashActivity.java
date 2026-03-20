package com.budgetmate.app.activities;

import androidx.core.splashscreen.SplashScreen;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import androidx.appcompat.app.AppCompatActivity;
import com.budgetmate.app.R;
import com.budgetmate.app.utils.NotificationHelper;
import com.budgetmate.app.utils.PinManager;
import com.google.firebase.auth.FirebaseAuth;

public class SplashActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);

        PinManager pinManager = new PinManager(this);
        setContentView(R.layout.activity_splash);
        NotificationHelper.createChannels(this);

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            Intent intent;
            boolean firebaseSignedIn = FirebaseAuth.getInstance().getCurrentUser() != null;

            if (!firebaseSignedIn) {
                // No Firebase session → go to login
                intent = new Intent(this, LoginActivity.class);
            } else if (pinManager.hasPin()) {
                // Signed in + PIN set → PIN screen
                intent = new Intent(this, PinLoginActivity.class);
            } else {
                // Signed in, no PIN yet → main app
                intent = new Intent(this, MainActivity.class);
            }
            startActivity(intent);
            finish();
        }, 1800);
    }
}
