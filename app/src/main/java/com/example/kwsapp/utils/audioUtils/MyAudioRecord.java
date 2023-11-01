package com.example.kwsapp.utils.audioUtils;

import android.annotation.SuppressLint;
import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

public class MyAudioRecord {
    private int SAMPLE_RATE_INHZ = 16000;
    private int IN_CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO;
    private int OUT_CHANNEL_CONFIG = AudioFormat.CHANNEL_OUT_MONO;
    private int AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT;
    private static AudioRecord audioRecord;
    private Context context;

    public boolean isRecording() {
        return isRecording;
    }

    public void setRecording(boolean recording) {
        isRecording = recording;
    }

    private boolean isRecording = false;
    private int bufferSize;
    private Thread recordingThread;
    private OnAudioRecordListener mListener;


    public interface OnAudioRecordListener {
        void onRecordStart();
        void onRecordStop();
        void onRecordError();
    }

    @SuppressLint("MissingPermission")
    public MyAudioRecord(Context appContext, int simpleRate, int inChannel, int audioFormat) {
        context = appContext;
        SAMPLE_RATE_INHZ = simpleRate;
        IN_CHANNEL_CONFIG = inChannel;
        AUDIO_FORMAT = audioFormat;
        bufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE_INHZ, IN_CHANNEL_CONFIG, AUDIO_FORMAT);
        audioRecord = new AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE_INHZ, IN_CHANNEL_CONFIG, AUDIO_FORMAT, bufferSize);
    }

    @SuppressLint("MissingPermission")
    public MyAudioRecord(Context appContext) {
        context = appContext;
        bufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE_INHZ, IN_CHANNEL_CONFIG, AUDIO_FORMAT);
        audioRecord = new AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE_INHZ, IN_CHANNEL_CONFIG, AUDIO_FORMAT, bufferSize);
    }


    public void startRecording(float durationSeconds, String outWavFile) throws IOException {

        isRecording = true;
        File pcmFile = new File(context.getExternalFilesDir("audioFile"), "tmp_record.pcm");
        if (pcmFile.exists()) pcmFile.delete();
        pcmFile.createNewFile();
        if (mListener != null) {
            mListener.onRecordStart();
        }
        recordingThread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    audioRecord.startRecording();
                    FileOutputStream fos = new FileOutputStream(pcmFile);
                    BufferedOutputStream bos = new BufferedOutputStream(fos);
                    DataOutputStream dos = new DataOutputStream(bos);
                    int recordDurationMs = (int) durationSeconds * 1000;
                    bufferSize = (int) (durationSeconds * SAMPLE_RATE_INHZ);
                    short[] audioBuffer = new short[bufferSize];
                    long startTime = System.currentTimeMillis();

                    while (isRecording && System.currentTimeMillis() - startTime < recordDurationMs) {
                        int read = audioRecord.read(audioBuffer, 0, audioBuffer.length);
                        for (int i = 0; i < read; i++) {
                            dos.writeShort(audioBuffer[i]);
                        }
                    }
                    audioRecord.stop();
                    dos.close();
                    bos.close();
                    fos.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        });
        recordingThread.start();
    }

    public void stopRecording() {
        if (audioRecord != null && isRecording) {
            isRecording = false;
            audioRecord.stop();
            audioRecord.release();

            if (mListener != null) {
                mListener.onRecordStop();
            }
        }
        isRecording = false;
        if (recordingThread != null) {
            try {
                recordingThread.join();
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
        audioRecord.release();
    }

    public void setOnAudioRecordListener(OnAudioRecordListener listener) {
        mListener = listener;
    }
}
