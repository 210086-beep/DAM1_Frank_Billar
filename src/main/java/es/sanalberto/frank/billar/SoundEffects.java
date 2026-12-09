package es.sanalberto.frank.billar;

// =========================================================================
// MÓDULO 13: AUDIO PROCEDURAL (Futuro fichero: SoundEffects.java)
// =========================================================================

import javax.sound.sampled.*;

/**
 * Sistema de audio sintetizado procedural para sonidos de billar
 * (clack de bolas de resina y caída en tronera).
 */
public class SoundEffects {
    private static Clip[] ballClips;
    private static int clipIndex = 0;
    private static Clip pocketClip;
    private static boolean soundAvailable = true;

    static {
        try {
            ballClips = new Clip[8];
            for (int i = 0; i < ballClips.length; i++) {
                ballClips[i] = generateBallClackClip();
            }
            pocketClip = generatePocketClip();
        } catch (Throwable t) {
            soundAvailable = false;
        }
    }

    private static Clip generateBallClackClip() throws Exception {
        int sampleRate = 44100;
        int numSamples = (int) (sampleRate * 0.035); // 35 ms
        byte[] buffer = new byte[numSamples * 2];

        for (int i = 0; i < numSamples; i++) {
            double t = (double) i / sampleRate;
            double decay = Math.exp(-t * 140.0);
            double freq1 = 2500.0 * Math.exp(-t * 25.0);
            double freq2 = 1520.0;
            double sample = (0.65 * Math.sin(2 * Math.PI * freq1 * t)
                    + 0.35 * Math.sin(2 * Math.PI * freq2 * t)) * decay;

            short s = (short) (sample * 28000);
            buffer[i * 2] = (byte) (s & 0xff);
            buffer[i * 2 + 1] = (byte) ((s >> 8) & 0xff);
        }

        AudioFormat format = new AudioFormat(sampleRate, 16, 1, true, false);
        DataLine.Info info = new DataLine.Info(Clip.class, format);
        Clip clip = (Clip) AudioSystem.getLine(info);
        clip.open(format, buffer, 0, buffer.length);
        return clip;
    }

    private static Clip generatePocketClip() throws Exception {
        int sampleRate = 44100;
        int numSamples = (int) (sampleRate * 0.08); // 80 ms
        byte[] buffer = new byte[numSamples * 2];

        for (int i = 0; i < numSamples; i++) {
            double t = (double) i / sampleRate;
            double decay = Math.exp(-t * 45.0);
            double sample = Math.sin(2 * Math.PI * 180.0 * (1.0 - t * 4.5) * t) * decay;

            short s = (short) (sample * 24000);
            buffer[i * 2] = (byte) (s & 0xff);
            buffer[i * 2 + 1] = (byte) ((s >> 8) & 0xff);
        }

        AudioFormat format = new AudioFormat(sampleRate, 16, 1, true, false);
        DataLine.Info info = new DataLine.Info(Clip.class, format);
        Clip clip = (Clip) AudioSystem.getLine(info);
        clip.open(format, buffer, 0, buffer.length);
        return clip;
    }

    public static void playBallCollision(float intensity) {
        if (!soundAvailable || ballClips == null) return;
        try {
            Clip clip = ballClips[clipIndex];
            clipIndex = (clipIndex + 1) % ballClips.length;
            if (clip.isRunning()) clip.stop();
            clip.setFramePosition(0);

            if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                float vol = Math.min(1.0f, Math.max(0.08f, intensity));
                float dB = (float) (Math.log10(vol) * 20.0);
                if (dB < -30.0f) dB = -30.0f;
                gain.setValue(dB);
            }
            clip.start();
        } catch (Throwable ignored) {
        }
    }

    public static void playPocket() {
        if (!soundAvailable || pocketClip == null) return;
        try {
            if (pocketClip.isRunning()) pocketClip.stop();
            pocketClip.setFramePosition(0);
            pocketClip.start();
        } catch (Throwable ignored) {
        }
    }
}