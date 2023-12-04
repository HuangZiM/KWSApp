package com.example.kwsapp;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Color;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.method.ScrollingMovementMethod;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.kwsapp.adapter.CustomSpinnerAdapter;
import com.example.kwsapp.model.CombinationModel;
import com.example.kwsapp.utils.CustomCommonUtils;
import com.example.kwsapp.utils.audioUtils.CustomAudioRecord;
import com.example.kwsapp.widget.AntiAudioWaveSurfaceView;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class ModelTestActivity extends AppCompatActivity {
    private static final int SAMPLE_RATE_IN_HZ = 16000;
    private static final int IN_CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO;
    private static final int OUT_CHANNEL_CONFIG = AudioFormat.CHANNEL_OUT_MONO;
    private static final int AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT;
    private static final double RECORD_DURATION_SECONDS = 2.5f;
    private static final double INTERVAL_SECONDS = 0.5f;
    private static final int AUDIO_BUFFER_SIZE = (int) (RECORD_DURATION_SECONDS * SAMPLE_RATE_IN_HZ);
    private static final int OVERLAP_BUFFER_SIZE = (int) ((RECORD_DURATION_SECONDS-INTERVAL_SECONDS)*SAMPLE_RATE_IN_HZ);
    private static final int NEW_RECORD_BUFFER_SIZE = (int) (INTERVAL_SECONDS * SAMPLE_RATE_IN_HZ);
    private static final String EMBEDDING_MODEL_NAME = "embeddingModel.tflite";
    private static String ENABLE_TRAIN_MODEL_NAME;
    private static Button btnStartRecord;
    private CustomSpinnerAdapter customSpinnerAdapter;
    private static AudioRecord audioRecord;
    private static TextView resultView;
    private boolean mIsRecording = false;
    private short[] audioBuffer;
    private float[] floatBuffer;
    private float[] overlapBuffer;
    private static Context context;
    private Spinner sprSelectModel;
    private File trainedModelDir;
    private File trainedModelLabelDir;
    private ArrayList<String> modelFile;
    private String SELECTED_MODEL_CKPT;
    private CombinationModel combinationModel;
    private static String[] indexToLabel;
    private static ScheduledThreadPoolExecutor executor;
    private SimpleDateFormat dateFormat;
    private String resultText="";
    private Handler handler;
    private AntiAudioWaveSurfaceView audioWaveView;
    /**
     * 音频唤醒任务
     */
    private Runnable classifyRunnable = new Runnable() {
        @Override
        public void run() {
            classifyRecord();
//            test();
//            handler.postDelayed(this::run, 300L);
        }
    };

    public void test(){
        String time = dateFormat.format(new Date());
        resultText+="CurrentTime : "+time+"\n  --- "+" : "+"1\n";
        // 结果显示
        resultView.setText(resultText);

    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_test_model);
        context = this;
        dateFormat = new SimpleDateFormat("HH:mm:ss:SSS");

        handler = new Handler();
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

        audioWaveView = findViewById(R.id.audioWaveView);
        audioWaveView.stop();

        resultView = findViewById(R.id.result_text_view);
        resultView.setMovementMethod(ScrollingMovementMethod.getInstance()); // 可滚动
        resultView.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {

            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {

            }

            @Override
            public void afterTextChanged(Editable s) {
                // 自动滚动到底部
                int offset = resultView.getLineCount() * resultView.getLineHeight() - resultView.getHeight()+80;
                if (offset>0) {
                    resultView.scrollTo(0,offset);
                }
            }
        });

        btnStartRecord = findViewById(R.id.startRecord);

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

        btnStartRecord.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (combinationModel!=null){
                    if (mIsRecording) {
                        stopRecording();
                        btnStartRecord.setText("开始测试");
                        btnStartRecord.setBackgroundColor(Color.rgb(90,115,255));
                    } else {
                        startAudioClassification();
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
    private void startAudioClassification() {
        // 初始化录音
        audioRecord = new AudioRecord(MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE_IN_HZ, IN_CHANNEL_CONFIG, AUDIO_FORMAT, AUDIO_BUFFER_SIZE*2);

        if (audioRecord.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) {
            return;
        }
        audioRecord.startRecording();
        mIsRecording = true;

        CustomCommonUtils.showCustomToast(context,"正在录制中......");
//        handler.postDelayed(classifyRunnable, 300L); // 首次延迟300毫秒后开始录制
        executor = new ScheduledThreadPoolExecutor(1);

        // 启动线程池执行任务
        executor.scheduleAtFixedRate(
                classifyRunnable,
                0L,
                (long) (INTERVAL_SECONDS*1000L),
                TimeUnit.MILLISECONDS);
    }

    /**
     * 停止录音
     */
    private void stopRecording() {
        mIsRecording = false;
        overlapBuffer=null;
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
//        floatBuffer = new float[AUDIO_BUFFER_SIZE];
        floatBuffer = new float[NEW_RECORD_BUFFER_SIZE]; // 8000

        audioWaveView.start();
        // 初始化录音缓冲区
        audioBuffer = new short[NEW_RECORD_BUFFER_SIZE];

        // 初始化重叠缓冲区
        if (overlapBuffer==null){
            overlapBuffer = new float[OVERLAP_BUFFER_SIZE]; //  2s 重叠部分
        }

        int read = audioRecord.read(audioBuffer, 0, audioBuffer.length);
        audioWaveView.putAudioData(audioBuffer);
        Log.e("Check", String.valueOf(read));
        for (int i = 0; i < read; i++) {
            floatBuffer[i] = (float) audioBuffer[i] / 32768.0f;
        }

        // 重叠部分加上读取部分 = 整段2.5秒音频
        float[] audioFloat = new float[overlapBuffer.length + floatBuffer.length];
        System.arraycopy(overlapBuffer,0,audioFloat,0,overlapBuffer.length);
        System.arraycopy(floatBuffer,0,audioFloat,overlapBuffer.length,floatBuffer.length);

        float[][] inputData = new float[1][audioFloat.length];
        inputData[0]=audioFloat;
        float[] infer = combinationModel.infer(inputData);

        // 重叠部分更改为上一段音频的后2秒
        System.arraycopy(audioFloat,audioFloat.length-OVERLAP_BUFFER_SIZE,overlapBuffer,0,OVERLAP_BUFFER_SIZE);

        // 找出最大值和索引值;
        int maxIndex = CustomCommonUtils.findMaxIndex_jdk1_8(infer);
        float maxValue = infer[maxIndex];

        String time = dateFormat.format(new Date());
        resultText+="CurrentTime : "+time+"\n  --- "+indexToLabel[maxIndex]+" : "+String.format("%.2f",maxValue*100)+"%\n\n";
        // 结果显示
        resultView.setText(resultText);

        // 播放音频 如果显示音频波形图 播放会失败
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            if (maxIndex==2){
//                    CustomAudioRecord.playStream(context.getAssets().openFd("audio/hei.wav"));
//                    Thread.sleep((1250L));
                overlapBuffer = new float[OVERLAP_BUFFER_SIZE];
            }
        }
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

    @Override
    protected void onStart() {
        super.onStart();
    }

    @Override
    protected void onStop() {
        super.onStop();

    }

    @Override
    protected void onPause() {
        super.onPause();
        audioWaveView.stop();

    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopRecording();
    }
}