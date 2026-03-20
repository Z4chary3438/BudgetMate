package com.budgetmate.app.receivers;

import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.budgetmate.app.R;
import com.budgetmate.app.activities.MainActivity;
import com.budgetmate.app.utils.NotificationHelper;

public class ReminderWorker extends Worker {

    private static final int NOTIF_ID = 8001;

    public ReminderWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        showNotification(getApplicationContext());
        return Result.success();
    }

    private void showNotification(Context context) {
        // Ensure channels exist
        NotificationHelper.createChannels(context);

        // Tap opens the app
        Intent openApp = new Intent(context, MainActivity.class);
        openApp.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT |
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent pendingOpen = PendingIntent.getActivity(context, 0, openApp, flags);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(
                context, NotificationHelper.CHANNEL_REMINDER)
                .setSmallIcon(R.drawable.ic_bell)
                .setContentTitle("💰 Update Your Expenses")
                .setContentText("Don't forget to log today's transactions in BudgetMate!")
                .setStyle(new NotificationCompat.BigTextStyle()
                        .bigText("Take a moment to record today's expenses and keep your budget on track."))
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setContentIntent(pendingOpen)
                .setAutoCancel(true);

        NotificationManager nm =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.notify(NOTIF_ID, builder.build());
    }
}
