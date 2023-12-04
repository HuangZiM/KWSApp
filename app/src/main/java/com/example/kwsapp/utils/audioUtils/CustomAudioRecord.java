package com.example.kwsapp.utils.audioUtils;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Build;
import android.util.Log;

import androidx.annotation.RequiresApi;

import com.example.kwsapp.utils.CustomCommonUtils;
import com.example.kwsapp.utils.PcmToWavUtil;
import com.example.kwsapp.widget.AntiAudioWaveSurfaceView;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;

public class CustomAudioRecord {
    private int SAMPLE_RATE_INHZ = 16000;
    private int IN_CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO;
    private static int OUT_CHANNEL_CONFIG = AudioFormat.CHANNEL_OUT_MONO;
    private static int AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT;
    private AudioRecord audioRecord;
    private Context context;
    private static boolean isRecording = false;
    private int bufferSize;
    private Thread recordingThread;
    private AntiAudioWaveSurfaceView antiAudioWaveView;
    public boolean isRecording() {
        return isRecording;
    }

    public void setRecording(boolean recording) {
        isRecording = recording;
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

    @SuppressLint("MissingPermission")
    public CustomAudioRecord(Context appContext, AntiAudioWaveSurfaceView antiAudioWaveView) {
        this.context = appContext;
        this.antiAudioWaveView = antiAudioWaveView;
        this.bufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE_INHZ, IN_CHANNEL_CONFIG, AUDIO_FORMAT);
        this.audioRecord = new AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE_INHZ, IN_CHANNEL_CONFIG, AUDIO_FORMAT, bufferSize);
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
        if (antiAudioWaveView==null){
            CustomCommonUtils.showCustomToast(context,"没定义波形图参数");
            return;
        }
        antiAudioWaveView.stop();
        audioRecord.startRecording();
        Log.e("check","------------"+outWavFile);

        File pcmFile = new File(context.getExternalFilesDir("audioFile"), "tmp_record.pcm");

        if (pcmFile.exists()) pcmFile.delete();
        pcmFile.createNewFile();

        FileOutputStream fos = new FileOutputStream(pcmFile);
        BufferedOutputStream bos = new BufferedOutputStream(fos);
        DataOutputStream dos = new DataOutputStream(bos);

        int recordDurationMs = (int) durationSeconds * 1000;
        bufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE_INHZ, IN_CHANNEL_CONFIG, AUDIO_FORMAT);
        short[] audioBuffer = new short[bufferSize];
        long startTime = System.currentTimeMillis();
        while (isRecording) {
            antiAudioWaveView.start();
            int bufferRead = audioRecord.read(audioBuffer, 0, audioBuffer.length);
            antiAudioWaveView.putAudioData(audioBuffer);
            for (int i = 0; i < bufferRead; i++) {
                dos.writeShort(audioBuffer[i]);
            }
            long currentTime = System.currentTimeMillis();
            if (currentTime - startTime >= recordDurationMs) {
                stopRecording();
                antiAudioWaveView.stop();
                break;
            }
        }
        dos.close();
        bos.close();
        fos.close();
        convertWavFile(pcmFile.getAbsolutePath(),outWavFile,false);
    }

    public void audioRecord(float durationSeconds, String outWavFile, AntiAudioWaveSurfaceView antiAudioWaveView) throws IOException {

        antiAudioWaveView.stop();
        audioRecord.startRecording();
        Log.e("check","------------"+outWavFile);

        File pcmFile = new File(context.getExternalFilesDir("audioFile"), "tmp_record.pcm");

        if (pcmFile.exists()) pcmFile.delete();
        pcmFile.createNewFile();

        FileOutputStream fos = new FileOutputStream(pcmFile);
        BufferedOutputStream bos = new BufferedOutputStream(fos);
        DataOutputStream dos = new DataOutputStream(bos);

        int recordDurationMs = (int) durationSeconds * 1000;
        bufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE_INHZ, IN_CHANNEL_CONFIG, AUDIO_FORMAT);
        short[] audioBuffer = new short[bufferSize];
        long startTime = System.currentTimeMillis();
        while (isRecording) {
            antiAudioWaveView.start();
            int bufferRead = audioRecord.read(audioBuffer, 0, audioBuffer.length);
            antiAudioWaveView.putAudioData(audioBuffer);
            for (int i = 0; i < bufferRead; i++) {
                dos.writeShort(audioBuffer[i]);
            }
            long currentTime = System.currentTimeMillis();
            if (currentTime - startTime >= recordDurationMs) {
                stopRecording();
                break;
            }
        }
        dos.close();
        bos.close();
        fos.close();
        convertWavFile(pcmFile.getAbsolutePath(),outWavFile,false);
    }
    public void stopRecording() {
        isRecording=false;
        if (audioRecord!=null) {
            audioRecord.stop();
            audioRecord.release();
        }
        audioRecord=null;
    }

    /**
     * PCM文件转为Wav文件
     * @param inputFile 输入文件路径
     * @param outputFile 输出文件路径
     * @param deleteOrg 是否删除源文件
     */
    static void convertWavFile(String inputFile,String outputFile,boolean deleteOrg){
        PcmToWavUtil pcmToWavUtil = new PcmToWavUtil();
        pcmToWavUtil.pcmToWav(inputFile,outputFile,deleteOrg);
    }


    /**
     * 播放Wav文件
     * @param filePath 文件路径
     */
    public static void playWav(String filePath) throws IOException{
        MediaPlayer mediaPlayer = new MediaPlayer();
        mediaPlayer.setDataSource(filePath); //设置WAV文件的路径
        mediaPlayer.prepare();
        mediaPlayer.start();
    }

    /**
     * 播放 目标文件
     * @param assetFileDescriptor 文件的描述器，适应安卓的assets路径
     */
    @RequiresApi(api = Build.VERSION_CODES.N)
    public static void playStream(AssetFileDescriptor assetFileDescriptor) throws IOException, InterruptedException {
        MediaPlayer mediaPlayer = new MediaPlayer();
        if (!mediaPlayer.isPlaying()) {
            mediaPlayer.setDataSource(assetFileDescriptor);
            mediaPlayer.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mp) {
                    // release the MediaPlayer object after playback is complete
                    mp.release();
                }
            });
            mediaPlayer.prepare();
            mediaPlayer.start();
        }
    }


    /**
     * 播放PCM 文件
     * @param pcmFilePath 文件路径
     */
    public static void playPcm(String pcmFilePath) throws IOException{
        File pcmFile = new File(pcmFilePath);
        int simpleRate = 16000;
        // 读 pcm 文件
        int length = (int)pcmFile.length()/2;
        if(!pcmFile.exists() || length==0) {
            return;
        }
        short[] data = new short[length];
        FileInputStream fis = new FileInputStream(pcmFile);
        BufferedInputStream bis = new BufferedInputStream(fis);
        DataInputStream dis = new DataInputStream(bis);
        int i=0;
        while(dis.available()>0) {
            data[i] = dis.readShort();
            i++;
        }
        dis.close();
        bis.close();
        fis.close();

        AudioTrack audioTrack = new AudioTrack(AudioManager.STREAM_MUSIC, simpleRate, OUT_CHANNEL_CONFIG, AUDIO_FORMAT, length*2, AudioTrack.MODE_STREAM);
        audioTrack.play();
        audioTrack.write(data, 0, length);
        audioTrack.stop();
    }

    /**
     * 读WAV文件转为float数据
     * @param wavFile 文件路径
     */
    public static float[] readWavFile(String wavFile) {
        File file = new File(wavFile);
        if (!file.exists()){
            throw new IllegalArgumentException("file not exist");
        }

        DataInputStream dis = null;
        // 读取音频数据
        byte[] header = new byte[44];
        byte[] data = new byte[(int) (file.length() - header.length)];
        try {
            dis = new DataInputStream(new FileInputStream(file));
            // 读取wav文件头信息
            dis.read(header);

            // 解析wav文件头信息
            int channels = header[22]; // 通道数
            int sampleRate = (int) ((header[24] & 0xff) | (header[25] & 0xff) << 8 | (header[26] & 0xff) << 16 | (header[27] & 0xff) << 24); // 采样率
            int bitsPerSample = (int) ((header[34] & 0xff) | (header[35] & 0xff) << 8); // 采样位数
            Log.e("check","simplerate: "+sampleRate+"\nbitsPerSample: "+bitsPerSample+"\nchannels: "+channels);
            // 只支持16位采样位数和1通道
            if (bitsPerSample != 16 || channels != 1) {
                throw new IllegalArgumentException("Unsupported audio format");
            }

            dis.read(data);
            dis.close();
        } catch (FileNotFoundException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        short[] audioData = new short[data.length / 2];
        ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(audioData);

        // 解析音频数据为float数组
        float[] audioFloat = new float[40000];

        // 根据长度 >40000: 取前40000; <40000: 计算差距随机数，设置起始位置开始填充数据
        int offset = 0;
        Random random = new Random();
        int b = audioFloat.length - audioData.length;
        if (b != 0) {
            offset = random.nextInt(Math.abs(b));
        }

        for (int i = 0; i < audioData.length; i++) {
            if (i==audioFloat.length) break;
            if (b>0) {
                audioFloat[i + offset] = (float) audioData[i] / 32768.0f;
            }
            if (b<=0) {
                audioFloat[i] = (float) audioData[i + offset] / 32768.0f;
            }
        }
        return audioFloat;
    }

    /**
     * 读大端序的二进制文件
     * @param filePathBin 二进制文件路径
     */
    public static float[] readWavFileBin(String filePathBin){
        int len = (int)(new File(filePathBin).length() / 4);
        byte[] bytes = new byte[(int) new File(filePathBin).length()];
        float[] floats = new float[len];
        try {
            FileInputStream fis = new FileInputStream(filePathBin);
            DataInputStream dis = new DataInputStream(fis);
            dis.read(bytes);
            ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN).asFloatBuffer().get(floats);
        } catch (FileNotFoundException e) {
            e.printStackTrace();
        } catch (IOException e) {
            e.printStackTrace();
        }
        return floats;
    }

    /**
     * 读大端序的二进制文件
     * @param inputStream 二进制文件路径，适应安卓的assets路径
     */
    public static float[] readWavFileBin(InputStream inputStream){
//        FileInputStream fis = (FileInputStream) inputStream;
        int len = 0;
        try {
            len = inputStream.available();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        byte[] bytes = new byte[len];
        float[] floats = new float[len/4];
        try {
            DataInputStream dis = new DataInputStream(inputStream);
            dis.read(bytes);
            ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN).asFloatBuffer().get(floats);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        return floats;
    }

    /**
     * 保存为pcm文件
     * @param audioBuffer
     */
    public static void toPcm(short[] audioBuffer, File pcmFile){
        FileOutputStream fos = null;
        DataOutputStream dos = null;
        if (pcmFile.exists()) pcmFile.delete();
        try {
            pcmFile.createNewFile();
            fos = new FileOutputStream(pcmFile);
            dos = new DataOutputStream(fos);
            for (short data : audioBuffer) {
                dos.writeShort(data);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }finally {
            if (dos!=null){
                try {
                    dos.close();
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }
            if (fos!=null){
                try {
                    fos.close();
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }
        }
    }
}


