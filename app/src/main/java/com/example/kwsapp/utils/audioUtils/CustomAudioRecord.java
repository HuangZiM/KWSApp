package com.example.kwsapp.utils.audioUtils;

import static androidx.constraintlayout.helper.widget.MotionEffect.TAG;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Color;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Environment;
import android.util.Log;

import com.example.kwsapp.utils.CustomCommonUtils;
import com.example.kwsapp.utils.PcmToWavUtil;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;

public class CustomAudioRecord {
    private static int SAMPLE_RATE_INHZ = 16000;
    private int IN_CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO;
    private int OUT_CHANNEL_CONFIG = AudioFormat.CHANNEL_OUT_MONO;
    private int AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT;
    private static AudioRecord audioRecord;
    private static Context context;
    private static boolean isRecording = false;
    private static int bufferSize;
    private static File pcmFile;
    private static File wavFile;

    public int getSampleRateInhz() {
        return SAMPLE_RATE_INHZ;
    }

    public static void setSampleRateInhz(int sampleRateInhz) {
        SAMPLE_RATE_INHZ = sampleRateInhz;
    }

    public boolean isRecording() {
        return isRecording;
    }

    public void setRecording(boolean recording) {
        isRecording = recording;
    }

    public static AudioRecord getAudioRecord() {
        return audioRecord;
    }

    @SuppressLint("MissingPermission")
    public CustomAudioRecord(Context appContext, int simpleRate, int inChannel, int audioFormat) {
        context = appContext;
        SAMPLE_RATE_INHZ = simpleRate;
        IN_CHANNEL_CONFIG = inChannel;
        AUDIO_FORMAT = audioFormat;
        bufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE_INHZ, IN_CHANNEL_CONFIG, AUDIO_FORMAT);
        audioRecord = new AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE_INHZ, IN_CHANNEL_CONFIG, AUDIO_FORMAT, bufferSize);
    }

    @SuppressLint("MissingPermission")
    public CustomAudioRecord(Context appContext) {
        context = appContext;
        bufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE_INHZ, IN_CHANNEL_CONFIG, AUDIO_FORMAT);
        audioRecord = new AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE_INHZ, IN_CHANNEL_CONFIG, AUDIO_FORMAT, bufferSize);
    }


    public void startRecording(){
        audioRecord.startRecording();
    }

    public void startRecord(float durationSeconds, String outWavFile) {
        bufferSize = (int) (durationSeconds * SAMPLE_RATE_INHZ);
        audioRecord.startRecording();
        isRecording = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    audioRecord(durationSeconds, outWavFile);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }
        }).start();
    }

    public void audioRecord(float durationSeconds, String outWavFile) throws IOException {
        Log.e("check","------------"+outWavFile);

        File pcmFile = new File(context.getExternalFilesDir("audioFile"), "tmp_record.pcm");
        Log.e("check","------------"+pcmFile.getAbsolutePath());
        if (pcmFile.exists()) pcmFile.delete();
        pcmFile.createNewFile();

        FileOutputStream fos = new FileOutputStream(pcmFile);
        BufferedOutputStream bos = new BufferedOutputStream(fos);
        DataOutputStream dos = new DataOutputStream(bos);

        int recordDurationMs = (int) durationSeconds * 1000;
        bufferSize = (int) (durationSeconds * SAMPLE_RATE_INHZ);
        short[] audioBuffer = new short[bufferSize];
        long startTime = System.currentTimeMillis();
        while (isRecording) {
            int bufferRead = audioRecord.read(audioBuffer, 0, audioBuffer.length);
            for (int i = 0; i < bufferRead; i++) {
                dos.writeShort(audioBuffer[i]);
            }
            long currentTime = System.currentTimeMillis();
            if (currentTime - startTime >= recordDurationMs) {
                stop();
                break;
            }
        }
        dos.close();
        bos.close();
        fos.close();
        convertWavFile(pcmFile.getAbsolutePath(),outWavFile,false);
    }


    public static void stop() {
        isRecording = false;
        if (audioRecord != null) {
        audioRecord.stop();
        audioRecord.release();
        }
    }

    static void convertWavFile(String inputFile,String outputFile,boolean deleteOrg){
        PcmToWavUtil pcmToWavUtil = new PcmToWavUtil();
        pcmToWavUtil.pcmToWav(inputFile,outputFile,deleteOrg);
    }

}


