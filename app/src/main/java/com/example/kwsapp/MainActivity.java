package com.example.kwsapp;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.kwsapp.adapter.CustomSpinnerAdapter;
import com.example.kwsapp.model.CombinationModel;
import com.example.kwsapp.utils.CustomCommonUtils;
import com.example.kwsapp.utils.audioUtils.CustomAudioRecord;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class MainActivity extends AppCompatActivity {
    private static final int SAMPLE_RATE_IN_HZ = 16000;
    private static final int IN_CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO;
    private static final int OUT_CHANNEL_CONFIG = AudioFormat.CHANNEL_OUT_MONO;
    private static final int AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT;
    private static final double RECORD_DURATION_S = 2.5; //0.975
    private static final int AUDIO_BUFFER_SIZE = (int) (RECORD_DURATION_S * SAMPLE_RATE_IN_HZ);
    private static final String EMBEDDING_MODEL_NAME = "embeddingModel.tflite";
    private static String ENABLE_TRAIN_MODEL_NAME;
    private static Button btnStartRecord;
    private static Button btnModelTrain;
    private CustomSpinnerAdapter customSpinnerAdapter;
    private static AudioRecord audioRecord;
    private static TextView resultView;
    private boolean mIsRecording = false;
    private short[] audioBuffer;
    private float[] floatBuffer;
    private static Context context;
    private Spinner sprSelectModel;
    private File trainedModelDir;
    private File trainedModelLabelDir;
    private ArrayList<String> modelFile;
    private String SELECTED_MODEL_CKPT;
    private CombinationModel combinationModel;
    private static String[] indexToLabel;
    private static ScheduledThreadPoolExecutor executor;

    /**
     * 音频唤醒任务
     */
    private Runnable task = new Runnable() {
        @Override
        public void run() {
            classifyRecord();
        }
    };
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        // 检查权限
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {

            ActivityCompat.requestPermissions(this, new String[] { Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE }, 1);
        }
        context = this;

        // 初始化录音缓冲区
        audioBuffer = new short[AUDIO_BUFFER_SIZE];

        trainedModelDir = context.getExternalFilesDir("modelCKPT");
        trainedModelLabelDir = context.getExternalFilesDir("modelLabels");
        if (!trainedModelDir.exists()) {
            trainedModelDir.mkdirs();
        }
        if (!trainedModelLabelDir.exists()) {
            trainedModelLabelDir.mkdirs();
        }
        String[] modelFileList = trainedModelDir.list();
        modelFile = new ArrayList<>();
        for (int i = 0; i < modelFileList.length; i++) {
            modelFile.add(modelFileList[i]);
        }

        resultView = findViewById(R.id.result_text_view);
        btnStartRecord = findViewById(R.id.startRecord);
        btnModelTrain = findViewById(R.id.modelTrain);

        sprSelectModel = findViewById(R.id.select_model);
        customSpinnerAdapter = new CustomSpinnerAdapter(context, modelFile);

        sprSelectModel.setAdapter(customSpinnerAdapter);
        sprSelectModel.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                SELECTED_MODEL_CKPT = modelFile.get(position);
                Log.e("check", "SELECTED_MODEL_CKPT---: "+SELECTED_MODEL_CKPT);
                String[] split = SELECTED_MODEL_CKPT.trim().split("[_.]");
                String keyword = split[0];
                String modelName = split[1];

                // 创建已经训练的模型
                ENABLE_TRAIN_MODEL_NAME = modelName+".tflite";
                File CKPTFile = new File(trainedModelDir, SELECTED_MODEL_CKPT);
                Log.e("check","modelName -----> "+ENABLE_TRAIN_MODEL_NAME);
                Log.e("check","model abs path -----> "+CKPTFile.getAbsolutePath());
                combinationModel = new CombinationModel(context, EMBEDDING_MODEL_NAME, ENABLE_TRAIN_MODEL_NAME, CKPTFile);
                Log.e("check","模型已经加载完成");

                // 获取标签值
                String labelInputFile = new File(trainedModelLabelDir,
                        keyword +"_"+ modelName+ ".bin").getAbsolutePath();
                indexToLabel = CustomCommonUtils.readStringArrayFromFile(labelInputFile);
                Log.e("check","index2label---->"+indexToLabel[0]+indexToLabel[1]+indexToLabel[2]);
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        btnModelTrain.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // 创建 Intent 对象，指定目标活动
                Intent intent = new Intent(MainActivity.this, TrainModelActivity.class);
                // 启动目标活动
                startActivity(intent);
            }
        });

        btnStartRecord.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (combinationModel!=null){
                    if (mIsRecording) {
                        stopRecording();
                        btnStartRecord.setText("开始测试");
                        btnStartRecord.setBackgroundColor(Color.rgb(103,80,164));
                    } else {
                        continueRecordingTest();
                        btnStartRecord.setText("停止测试");
                        btnStartRecord.setBackgroundColor(Color.rgb(255,10,10));
                    }
                }else {
                    CustomCommonUtils.showCustomToast(context,"没有模型，请去训练一个!");
                }
            }
        });

    }

    /**
     * 持续录音测试
     */
    @SuppressLint("MissingPermission")
    private void continueRecordingTest() {
        // 初始化录音
        audioRecord = new AudioRecord(MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE_IN_HZ, IN_CHANNEL_CONFIG, AUDIO_FORMAT, AUDIO_BUFFER_SIZE*2);
        audioRecord.startRecording();
        mIsRecording = true;
        CustomCommonUtils.showCustomToast(context,"正在录制中......");

        executor = new ScheduledThreadPoolExecutor(1);
        // 启动线程池执行任务
        executor.scheduleAtFixedRate(task, 0, 1250, TimeUnit.MILLISECONDS);
    }

    /**
     * 停止录音
     */
    private void stopRecording() {
        mIsRecording = false;
        if (audioRecord != null) {
            audioRecord.stop();
            audioRecord.release();
            audioRecord = null;
        }
        if (executor!=null){
            executor.shutdown();
            executor=null;
        }
    }

    /**
     * 对录音输入到模型分类
     */
    private void classifyRecord(){
        floatBuffer = new float[AUDIO_BUFFER_SIZE];
        audioBuffer = new short[AUDIO_BUFFER_SIZE];
        int read = audioRecord.read(audioBuffer, 0, audioBuffer.length);
        Log.e("Check", String.valueOf(read));
        for (int i = 0; i < read; i++) {
            floatBuffer[i] = (float) audioBuffer[i] / Short.MAX_VALUE;
        }

        float[][] inputData = new float[1][floatBuffer.length];
        inputData[0]=floatBuffer;
        float[] infer = combinationModel.infer(inputData);

        // 找出最大值和索引值;
        int maxIndex = CustomCommonUtils.findMaxIndex_jdk1_8(infer);
        float maxValue = infer[maxIndex];

        // 播放音频
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            if (maxIndex==2){
                try {
                    CustomAudioRecord.playStream(context.getAssets().openFd("audio/hei.wav"));
                } catch (IOException e) {
                    throw new RuntimeException(e);
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
            }
        }

        // 结果显示
        resultView.setText(indexToLabel[maxIndex]+" : "+String.format("%.2f",maxValue*100)+"%");
    }

    /**
     * 返回页面时，重新获取数据并刷新页面
     */
    @Override
    protected void onResume() {
        super.onResume();

        String[] modelFileList = trainedModelDir.list();
        modelFile = new ArrayList<>();
        for (int i = 0; i < modelFileList.length; i++) {
            modelFile.add(modelFileList[i]);
        }
        customSpinnerAdapter = new CustomSpinnerAdapter(context, modelFile);
        sprSelectModel.setAdapter(customSpinnerAdapter);

        // 刷新Spinner，重新显示数据
        customSpinnerAdapter.notifyDataSetChanged();
    }
}