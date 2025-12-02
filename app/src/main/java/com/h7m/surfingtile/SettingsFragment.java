package com.h7m.surfingtile;

import android.os.Bundle;
import androidx.preference.PreferenceFragmentCompat;

public class SettingsFragment extends PreferenceFragmentCompat {

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        // 加载 res/xml/root_preferences.xml 文件中定义的设置项
        setPreferencesFromResource(R.xml.root_preferences, rootKey);
    }
}