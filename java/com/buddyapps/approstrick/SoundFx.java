package com.buddyapps.approstrick;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;

/** Small UI / game sounds synthesised on the fly with the Web Audio idea — here AudioTrack. */
public class SoundFx {

    private static final int SR = 44100;
    private static final int SINE = 0;
    private static final int TRIANGLE = 1;

    private boolean muted = false;
    private final Handler handler = new Handler(Looper.getMainLooper());

    public void setMuted(boolean m) {
        muted = m;
    }

    public boolean isMuted() {
        return muted;
    }

    /** A drawn line: a short wooden click (400Hz -> 100Hz). */
    public void click() {
        sweep(400, 100, 100, SINE, 0.32f);
    }

    /** A completed shape: E5 then G5. */
    public void boxCompleted() {
        notes(new double[]{659.25, 783.99}, 110, TRIANGLE, 0.34f);
    }

    /** A tapped button (800Hz -> 400Hz). */
    public void uiClick() {
        sweep(800, 400, 60, SINE, 0.22f);
    }

    /** Rising melody on a win or a draw, falling one when the human lost. */
    public void gameOver(boolean victory) {
        if (victory) {
            notes(new double[]{523.25, 659.25, 783.99, 1046.5}, 130, TRIANGLE, 0.32f);
        } else {
            notes(new double[]{392.0, 369.99, 349.23, 293.66}, 170, TRIANGLE, 0.32f);
        }
    }

    private void sweep(double f0, double f1, int ms, int wave, float amp) {
        if (muted) return;
        playBuffer(tone(f0, f1, ms, wave, amp));
    }

    private void notes(double[] freqs, int msEach, int wave, float amp) {
        if (muted) return;
        int silence = Math.round(SR * 0.012f);
        short[][] parts = new short[freqs.length][];
        int total = 0;
        for (int i = 0; i < freqs.length; i++) {
            parts[i] = tone(freqs[i], freqs[i], msEach, wave, amp);
            total += parts[i].length + silence;
        }
        short[] buf = new short[total];
        int at = 0;
        for (short[] p : parts) {
            System.arraycopy(p, 0, buf, at, p.length);
            at += p.length + silence;
        }
        playBuffer(buf);
    }

    private short[] tone(double f0, double f1, int ms, int wave, float amp) {
        int n = Math.max(16, ms * SR / 1000);
        short[] out = new short[n];
        double phase = 0;
        int attack = Math.max(1, Math.min(n / 8, Math.round(SR * 0.005f)));
        int release = Math.max(1, Math.min(n / 2, Math.round(SR * 0.05f)));
        for (int i = 0; i < n; i++) {
            double progress = (double) i / n;
            double f = f0 + (f1 - f0) * progress;
            phase += 2 * Math.PI * f / SR;
            double v;
            if (wave == TRIANGLE) {
                double p = phase / (2 * Math.PI);
                p -= Math.floor(p);
                v = 4 * Math.abs(p - 0.5) - 1;
            } else {
                v = Math.sin(phase);
            }
            double env = 1.0;
            if (i < attack) env = i / (double) attack;
            if (i > n - release) env = Math.min(env, (n - i) / (double) release);
            out[i] = (short) (v * env * amp * Short.MAX_VALUE);
        }
        return out;
    }

    private void playBuffer(final short[] buf) {
        if (muted || buf == null || buf.length == 0) return;
        try {
            final AudioTrack track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SR)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(buf.length * 2)
                    .build();
            track.write(buf, 0, buf.length);
            track.play();
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (track.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) track.stop();
                    } catch (Throwable ignored) {
                    }
                    try {
                        track.release();
                    } catch (Throwable ignored) {
                    }
                }
            }, buf.length * 1000L / SR + 200);
        } catch (Throwable ignored) {
        }
    }
}
