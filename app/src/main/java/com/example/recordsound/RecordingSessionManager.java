package com.example.recordsound;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaRecorder;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.os.Environment;
import android.os.PowerManager;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class RecordingSessionManager {

    private static final int CHANNEL_COUNT = 1;
    private static final int CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO;
    private static final int ENCODING = AudioFormat.ENCODING_PCM_16BIT;
    private static final String AAC_MIME_TYPE = MediaFormat.MIMETYPE_AUDIO_AAC;
    private static final int AAC_BITRATE = 128000;

    private static AudioRecord audioRecord;
    private static Thread recordingThread;
    private static MediaCodec aacEncoder;
    private static MediaMuxer mediaMuxer;
    private static int aacTrackIndex = -1;
    private static boolean muxerStarted = false;
    private static long encodedSamples = 0L;
    private static boolean recording = false;
    private static volatile boolean stopRequested = false;
    private static String currentFilePath;
    private static long recordingStartMs;
    private static int activeSampleRate;
    private static PowerManager.WakeLock wakeLock;

    private RecordingSessionManager() {
    }

    public static synchronized void start(Context context, int sampleRate) throws IOException {
        if (recording) return;

        File audioDir = new File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "AudioRecordings");
        if (!audioDir.exists()) {
            audioDir.mkdirs();
        }

        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        File audioFile = new File(audioDir, "audio_" + timeStamp + RecordingSettings.getExtension(RecordingSettings.FORMAT_M4A));
        currentFilePath = audioFile.getAbsolutePath();

        acquireWakeLock(context);
        try {
            activeSampleRate = resolveSampleRate(sampleRate);
            int minBufferSize = AudioRecord.getMinBufferSize(activeSampleRate, CHANNEL_CONFIG, ENCODING);
            if (minBufferSize <= 0) {
                throw new IOException("Unsupported sample rate for AudioRecord: " + activeSampleRate);
            }
            int bufferSize = Math.max(minBufferSize * 2, 4096);

            audioRecord = createAudioRecord(MediaRecorder.AudioSource.MIC, activeSampleRate, bufferSize);
            if (audioRecord == null) {
                throw new IOException("Failed to initialize AudioRecord");
            }

            initAacOutput(activeSampleRate);

            stopRequested = false;
            audioRecord.startRecording();

            recordingThread = new Thread(() -> captureLoop(bufferSize), "RecordSoundLiteAudioThread");
            recordingThread.start();
            recordingStartMs = System.currentTimeMillis();
            recording = true;
        } catch (IOException | RuntimeException e) {
            cleanupRecordingResources(true);
            currentFilePath = null;
            throw e;
        }
    }

    private static void captureLoop(int bufferSize) {
        byte[] pcmBuffer = new byte[bufferSize];
        while (!stopRequested) {
            AudioRecord localRecord = audioRecord;
            if (localRecord == null) {
                break;
            }
            int read = localRecord.read(pcmBuffer, 0, pcmBuffer.length);
            if (read <= 0) {
                continue;
            }

            int evenBytes = read - (read % 2);
            if (evenBytes <= 0) {
                continue;
            }
            try {
                encodePcmToAac(pcmBuffer, evenBytes);
            } catch (RuntimeException ignored) {
                break;
            }
        }
    }

    public static synchronized void stop() {
        if (!recording) return;
        stopRequested = true;
        if (recordingThread != null) {
            try {
                recordingThread.join(1500);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }

        releaseAudioRecord();
        finishAacEncoding();
        releaseWakeLock();
        recording = false;
        stopRequested = false;
    }

    public static synchronized boolean isRecording() {
        return recording;
    }

    public static synchronized String getCurrentFilePath() {
        return currentFilePath;
    }

    public static synchronized long getRecordingStartMs() {
        return recordingStartMs;
    }

    public static synchronized long getCurrentFileSizeBytes() {
        if (currentFilePath == null) return 0L;
        File file = new File(currentFilePath);
        return file.exists() ? file.length() : 0L;
    }

    private static AudioRecord createAudioRecord(int source, int sampleRate, int bufferSize) {
        try {
            AudioRecord record = new AudioRecord(
                    source,
                    sampleRate,
                    CHANNEL_CONFIG,
                    ENCODING,
                    bufferSize
            );
            if (record.getState() != AudioRecord.STATE_INITIALIZED) {
                record.release();
                return null;
            }
            return record;
        } catch (IllegalArgumentException | SecurityException e) {
            return null;
        }
    }

    private static void initAacOutput(int sampleRate) throws IOException {
        MediaFormat mediaFormat = MediaFormat.createAudioFormat(AAC_MIME_TYPE, sampleRate, CHANNEL_COUNT);
        mediaFormat.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
        mediaFormat.setInteger(MediaFormat.KEY_BIT_RATE, AAC_BITRATE);
        mediaFormat.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384);

        aacEncoder = MediaCodec.createEncoderByType(AAC_MIME_TYPE);
        aacEncoder.configure(mediaFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
        aacEncoder.start();

        mediaMuxer = new MediaMuxer(currentFilePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        aacTrackIndex = -1;
        muxerStarted = false;
        encodedSamples = 0L;
    }

    private static void encodePcmToAac(byte[] pcmData, int lengthBytes) {
        if (aacEncoder == null) {
            return;
        }
        int offset = 0;
        while (offset < lengthBytes) {
            int inputBufferIndex = aacEncoder.dequeueInputBuffer(10000);
            if (inputBufferIndex < 0) {
                drainAacEncoder(false);
                continue;
            }

            ByteBuffer inputBuffer = aacEncoder.getInputBuffer(inputBufferIndex);
            if (inputBuffer == null) {
                aacEncoder.queueInputBuffer(inputBufferIndex, 0, 0, 0, 0);
                continue;
            }
            inputBuffer.clear();
            int chunkSize = Math.min(inputBuffer.remaining(), lengthBytes - offset);
            inputBuffer.put(pcmData, offset, chunkSize);

            long presentationTimeUs = (encodedSamples * 1_000_000L) / Math.max(activeSampleRate, 1);
            aacEncoder.queueInputBuffer(inputBufferIndex, 0, chunkSize, presentationTimeUs, 0);
            encodedSamples += chunkSize / 2L;
            offset += chunkSize;
            drainAacEncoder(false);
        }
    }

    private static void finishAacEncoding() {
        if (aacEncoder == null) {
            releaseAacEncoder();
            return;
        }

        int inputBufferIndex = aacEncoder.dequeueInputBuffer(10000);
        if (inputBufferIndex >= 0) {
            long eosPtsUs = (encodedSamples * 1_000_000L) / Math.max(activeSampleRate, 1);
            aacEncoder.queueInputBuffer(
                    inputBufferIndex,
                    0,
                    0,
                    eosPtsUs,
                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
            );
        }
        drainAacEncoder(true);
        releaseAacEncoder();
    }

    private static void drainAacEncoder(boolean endOfStream) {
        if (aacEncoder == null) {
            return;
        }

        MediaCodec.BufferInfo bufferInfo = new MediaCodec.BufferInfo();
        int maxSpins = endOfStream ? 200 : 20;
        int spins = 0;
        while (spins < maxSpins) {
            int status = aacEncoder.dequeueOutputBuffer(bufferInfo, 10000);
            if (status == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!endOfStream) {
                    break;
                }
                spins++;
                continue;
            }
            if (status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                if (mediaMuxer != null && !muxerStarted) {
                    aacTrackIndex = mediaMuxer.addTrack(aacEncoder.getOutputFormat());
                    mediaMuxer.start();
                    muxerStarted = true;
                }
                continue;
            }
            if (status < 0) {
                break;
            }

            ByteBuffer outputBuffer = aacEncoder.getOutputBuffer(status);
            if (outputBuffer != null && bufferInfo.size > 0 && muxerStarted && mediaMuxer != null) {
                outputBuffer.position(bufferInfo.offset);
                outputBuffer.limit(bufferInfo.offset + bufferInfo.size);
                mediaMuxer.writeSampleData(aacTrackIndex, outputBuffer, bufferInfo);
            }
            aacEncoder.releaseOutputBuffer(status, false);

            if ((bufferInfo.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                break;
            }
        }
    }

    private static int resolveSampleRate(int preferredRate) {
        int[] candidates = new int[]{preferredRate, 48000, 44100, 22050, 16000};
        for (int rate : candidates) {
            int min = AudioRecord.getMinBufferSize(rate, CHANNEL_CONFIG, ENCODING);
            if (min > 0) {
                return rate;
            }
        }
        return 44100;
    }

    private static void cleanupRecordingResources(boolean deleteFileOnFailure) {
        stopRequested = true;
        releaseAudioRecord();
        releaseAacEncoder();
        if (recordingThread != null) {
            recordingThread = null;
        }
        releaseWakeLock();

        if (deleteFileOnFailure && currentFilePath != null) {
            File file = new File(currentFilePath);
            if (file.exists()) {
                //noinspection ResultOfMethodCallIgnored
                file.delete();
            }
        }
    }

    private static void releaseAudioRecord() {
        if (audioRecord != null) {
            try {
                audioRecord.stop();
            } catch (IllegalStateException ignored) {
            }
            audioRecord.release();
            audioRecord = null;
        }
    }

    private static void releaseAacEncoder() {
        if (aacEncoder != null) {
            try {
                aacEncoder.stop();
            } catch (RuntimeException ignored) {
            }
            aacEncoder.release();
            aacEncoder = null;
        }
        if (mediaMuxer != null) {
            try {
                if (muxerStarted) {
                    mediaMuxer.stop();
                }
            } catch (RuntimeException ignored) {
            }
            mediaMuxer.release();
            mediaMuxer = null;
        }
        aacTrackIndex = -1;
        muxerStarted = false;
        encodedSamples = 0L;
    }

    private static void acquireWakeLock(Context context) {
        if (wakeLock != null && wakeLock.isHeld()) {
            return;
        }
        PowerManager powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        if (powerManager == null) {
            return;
        }
        wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "RecordSoundLite:RecordingWakeLock"
        );
        wakeLock.setReferenceCounted(false);
        wakeLock.acquire();
    }

    private static void releaseWakeLock() {
        if (wakeLock != null) {
            if (wakeLock.isHeld()) {
                wakeLock.release();
            }
            wakeLock = null;
        }
    }
}
