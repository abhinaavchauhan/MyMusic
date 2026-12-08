package com.example.mymusic.audio;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

/**
 * In-process bridge exposing the active MusicPlaybackService audio effects,
 * live PCM visualizer processor, and playback error notifications to UI components.
 */
public final class AudioEngineBridge {

    private static final AudioEngineBridge INSTANCE = new AudioEngineBridge();

    private volatile AudioEffectsManager audioEffectsManager;
    private volatile LiveVisualizerProcessor visualizerProcessor;
    private final MutableLiveData<String> playbackErrorLiveData = new MutableLiveData<>();

    private AudioEngineBridge() {
    }

    public static AudioEngineBridge getInstance() {
        return INSTANCE;
    }

    public void register(AudioEffectsManager effectsManager, LiveVisualizerProcessor processor) {
        this.audioEffectsManager = effectsManager;
        this.visualizerProcessor = processor;
    }

    public void unregister() {
        this.audioEffectsManager = null;
        if (this.visualizerProcessor != null) {
            this.visualizerProcessor.setListener(null);
        }
        this.visualizerProcessor = null;
    }

    public AudioEffectsManager getAudioEffectsManager() {
        return audioEffectsManager;
    }

    public LiveVisualizerProcessor getVisualizerProcessor() {
        return visualizerProcessor;
    }

    public void postPlaybackError(String message) {
        playbackErrorLiveData.postValue(message);
    }

    public void clearPlaybackError() {
        playbackErrorLiveData.setValue(null);
    }

    public LiveData<String> getPlaybackError() {
        return playbackErrorLiveData;
    }
}
