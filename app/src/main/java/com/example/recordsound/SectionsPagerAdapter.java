package com.example.recordsound;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentStatePagerAdapter;

public class SectionsPagerAdapter extends FragmentStatePagerAdapter {

    private final Context context;
    private final String[] tabTitles;

    public SectionsPagerAdapter(@NonNull FragmentManager fm, @NonNull Context context) {
        // Usamos BEHAVIOR_RESUME_ONLY_CURRENT_FRAGMENT para que sólo se reanude el fragmento visible.
        super(fm, BEHAVIOR_RESUME_ONLY_CURRENT_FRAGMENT);
        this.context = context.getApplicationContext();
        this.tabTitles = new String[]{
                this.context.getString(R.string.tab_record),
                this.context.getString(R.string.tab_playback),
                this.context.getString(R.string.tab_settings)
        };
    }

    @NonNull
    @Override
    public Fragment getItem(int position) {
        switch (position) {
            case 0:
                return new RecordFragment();
            case 1:
                return new PlaybackFragment();
            case 2:
                return new SettingsFragment();
            default:
                throw new IllegalArgumentException("Posición de pestaña inválida: " + position);
        }
    }

    @Override
    public int getCount() {
        return tabTitles.length; // Número de pestañas
    }

    @Nullable
    @Override
    public CharSequence getPageTitle(int position) {
        if (position >= 0 && position < tabTitles.length) {
            return tabTitles[position];
        } else {
            return null;
        }
    }
}
