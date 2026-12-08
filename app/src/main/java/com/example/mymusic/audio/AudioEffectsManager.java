package com.example.mymusic.audio;

import android.content.Context;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;
import android.media.audiofx.Virtualizer;

import com.example.mymusic.utils.PreferenceManager;

/**
 * Manages hardware-backed Equalizer, BassBoost, and Virtualizer tied to ExoPlayer's audio session ID.
 */
public class AudioEffectsManager {

    private final PreferenceManager preferenceManager;
    private Equalizer equalizer;
    private BassBoost bassBoost;
    private Virtualizer virtualizer;
    private int currentAudioSessionId = 0;

    private boolean equalizerSupported = false;
    private boolean bassBoostSupported = false;
    private boolean virtualizerSupported = false;

    public AudioEffectsManager(Context context) {
        this.preferenceManager = new PreferenceManager(context);
    }

    public synchronized void attachToAudioSession(int audioSessionId) {
        if (audioSessionId <= 0 || audioSessionId == currentAudioSessionId) {
            return;
        }
        release();
        currentAudioSessionId = audioSessionId;

        try {
            equalizer = new Equalizer(0, audioSessionId);
            equalizerSupported = equalizer.getNumberOfBands() > 0;
        } catch (Exception e) {
            equalizer = null;
            equalizerSupported = false;
        }

        try {
            bassBoost = new BassBoost(0, audioSessionId);
            bassBoostSupported = bassBoost.getStrengthSupported();
        } catch (Exception e) {
            bassBoost = null;
            bassBoostSupported = false;
        }

        try {
            virtualizer = new Virtualizer(0, audioSessionId);
            virtualizerSupported = virtualizer.getStrengthSupported();
        } catch (Exception e) {
            virtualizer = null;
            virtualizerSupported = false;
        }

        applyPersistedSettings();
    }

    public synchronized void applyPersistedSettings() {
        boolean enabled = preferenceManager.isEqualizerEnabled();

        if (equalizer != null) {
            try {
                equalizer.setEnabled(enabled);
                short numBands = equalizer.getNumberOfBands();
                int preset = preferenceManager.getEqualizerPreset();
                if (preset >= 0 && preset < equalizer.getNumberOfPresets()) {
                    equalizer.usePreset((short) preset);
                } else {
                    short[] levels = preferenceManager.getEqualizerBandLevels(numBands);
                    short[] range = equalizer.getBandLevelRange();
                    for (short i = 0; i < numBands; i++) {
                        short clamped = (short) Math.max(range[0], Math.min(range[1], levels[i]));
                        equalizer.setBandLevel(i, clamped);
                    }
                }
            } catch (Exception ignored) {
            }
        }

        if (bassBoost != null) {
            try {
                bassBoost.setEnabled(enabled);
                if (bassBoostSupported) {
                    bassBoost.setStrength(preferenceManager.getBassBoostStrength());
                }
            } catch (Exception ignored) {
            }
        }

        if (virtualizer != null) {
            try {
                virtualizer.setEnabled(enabled);
                if (virtualizerSupported) {
                    virtualizer.setStrength(preferenceManager.getVirtualizerStrength());
                }
            } catch (Exception ignored) {
            }
        }
    }

    public synchronized void setEnabled(boolean enabled) {
        preferenceManager.setEqualizerEnabled(enabled);
        applyPersistedSettings();
    }

    public boolean isEnabled() {
        return preferenceManager.isEqualizerEnabled();
    }

    public boolean isEqualizerSupported() {
        return equalizerSupported && equalizer != null;
    }

    public boolean isBassBoostSupported() {
        return bassBoostSupported && bassBoost != null;
    }

    public boolean isVirtualizerSupported() {
        return virtualizerSupported && virtualizer != null;
    }

    public synchronized int getNumberOfBands() {
        return equalizer != null ? equalizer.getNumberOfBands() : 0;
    }

    public synchronized short[] getBandLevelRange() {
        return equalizer != null ? equalizer.getBandLevelRange() : new short[]{-1500, 1500};
    }

    public synchronized int getCenterFreqHz(short band) {
        return equalizer != null ? equalizer.getCenterFreq(band) / 1000 : 0;
    }

    public synchronized short getBandLevel(short band) {
        if (equalizer != null) {
            try {
                return equalizer.getBandLevel(band);
            } catch (Exception ignored) {
            }
        }
        return 0;
    }

    public synchronized void setBandLevel(short band, short level) {
        preferenceManager.setEqualizerPreset(-1);
        if (equalizer != null) {
            try {
                equalizer.setBandLevel(band, level);
                short count = equalizer.getNumberOfBands();
                short[] levels = new short[count];
                for (short i = 0; i < count; i++) {
                    levels[i] = equalizer.getBandLevel(i);
                }
                preferenceManager.setEqualizerBandLevels(levels);
            } catch (Exception ignored) {
            }
        }
    }

    public synchronized String[] getPresetNames() {
        if (equalizer == null) return new String[0];
        short count = equalizer.getNumberOfPresets();
        String[] names = new String[count];
        for (short i = 0; i < count; i++) {
            names[i] = equalizer.getPresetName(i);
        }
        return names;
    }

    public synchronized int getSelectedPreset() {
        return preferenceManager.getEqualizerPreset();
    }

    public synchronized void usePreset(short presetIndex) {
        preferenceManager.setEqualizerPreset(presetIndex);
        if (equalizer != null) {
            try {
                equalizer.usePreset(presetIndex);
                short count = equalizer.getNumberOfBands();
                short[] levels = new short[count];
                for (short i = 0; i < count; i++) {
                    levels[i] = equalizer.getBandLevel(i);
                }
                preferenceManager.setEqualizerBandLevels(levels);
            } catch (Exception ignored) {
            }
        }
    }

    public synchronized short getBassBoostStrength() {
        return preferenceManager.getBassBoostStrength();
    }

    public synchronized void setBassBoostStrength(short strength) {
        preferenceManager.setBassBoostStrength(strength);
        if (bassBoost != null && bassBoostSupported) {
            try {
                bassBoost.setStrength(strength);
            } catch (Exception ignored) {
            }
        }
    }

    public synchronized short getVirtualizerStrength() {
        return preferenceManager.getVirtualizerStrength();
    }

    public synchronized void setVirtualizerStrength(short strength) {
        preferenceManager.setVirtualizerStrength(strength);
        if (virtualizer != null && virtualizerSupported) {
            try {
                virtualizer.setStrength(strength);
            } catch (Exception ignored) {
            }
        }
    }

    public synchronized void resetToFlat() {
        preferenceManager.setEqualizerPreset(-1);
        int bands = getNumberOfBands();
        short[] flat = new short[bands];
        preferenceManager.setEqualizerBandLevels(flat);
        preferenceManager.setBassBoostStrength((short) 0);
        preferenceManager.setVirtualizerStrength((short) 0);
        applyPersistedSettings();
    }

    public synchronized void release() {
        currentAudioSessionId = 0;
        if (equalizer != null) {
            try {
                equalizer.release();
            } catch (Exception ignored) {
            }
            equalizer = null;
        }
        if (bassBoost != null) {
            try {
                bassBoost.release();
            } catch (Exception ignored) {
            }
            bassBoost = null;
        }
        if (virtualizer != null) {
            try {
                virtualizer.release();
            } catch (Exception ignored) {
            }
            virtualizer = null;
        }
        equalizerSupported = false;
        bassBoostSupported = false;
        virtualizerSupported = false;
    }
}
