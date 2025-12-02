package com.h7m.surfingtile;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar; // MODIFIED

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.widget.TextView;

import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.floatingactionbutton.FloatingActionButton; // MODIFIED

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    public static final String ACTION_LOG_BROADCAST = "com.h7m.surfingtile.ACTION_LOG";
    public static final String EXTRA_LOG_MESSAGE = "log_message";

    private TextView logTextView;
    private BroadcastReceiver logReceiver;
    private final StringBuilder logBuilder = new StringBuilder();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // ADDED: Make the app layout fullscreen to draw behind system bars
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        // ADDED: Set the status bar icons to a light color
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(false);
        setContentView(R.layout.activity_main);

        // MODIFIED: Setup the Material Toolbar
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        logTextView = findViewById(R.id.log_textview);
        logTextView.setText(""); // Clear initial text

        // MODIFIED: Use the FloatingActionButton instead of a regular Button
        FloatingActionButton settingsFab = findViewById(R.id.settings_fab);
        settingsFab.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, SettingsActivity.class);
            startActivity(intent);
        });

        logReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String message = intent.getStringExtra(EXTRA_LOG_MESSAGE);
                if (message != null && logTextView != null) {
                    String timestamp = new SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(new Date());
                    if (logBuilder.length() > 8000) {
                        logBuilder.delete(0, 3000);
                    }
                    logBuilder.append(timestamp).append(" ").append(message).append("\n");
                    logTextView.setText(logBuilder.toString());
                }
            }
        };
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter filter = new IntentFilter(ACTION_LOG_BROADCAST);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(logReceiver, filter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(logReceiver, filter);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        unregisterReceiver(logReceiver);
    }
}