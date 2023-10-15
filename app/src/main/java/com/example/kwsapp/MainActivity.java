package com.example.kwsapp;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Environment;
import android.util.Log;
import android.view.View;
import android.widget.Adapter;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.SpinnerAdapter;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.kwsapp.adapter.CustomSpinnerAdapter;
import com.example.kwsapp.model.BaseModel;
import com.example.kwsapp.model.CombinationModel;
import com.example.kwsapp.model.EnableTrainModel;
import com.example.kwsapp.model.MyClassifierModel;
import com.example.kwsapp.utils.CustomCommonUtils;
import com.example.kwsapp.utils.audioUtils.CustomAudioRecord;

import org.tensorflow.lite.DataType;
import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.support.audio.TensorAudio;
import org.tensorflow.lite.support.label.Category;
import org.tensorflow.lite.support.tensorbuffer.TensorBuffer;
import org.tensorflow.lite.task.audio.classifier.AudioClassifier;
import org.tensorflow.lite.task.audio.classifier.Classifications;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class MainActivity extends AppCompatActivity {
    private static final int SAMPLE_RATE_IN_HZ = 16000;
    private static final int IN_CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO;
    private static final int OUT_CHANNEL_CONFIG = AudioFormat.CHANNEL_OUT_MONO;
    private static final int AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT;
    private static final double RECORD_DURATION_S = 2.5; //0.975
    private static final int AUDIO_BUFFER_SIZE = (int) (RECORD_DURATION_S * SAMPLE_RATE_IN_HZ);
    private static final int RECORD_DURATION_MS = (int) (1000*RECORD_DURATION_S);
    private static final String BASE_MODEL_NAME = "baseModel.tflite";
    private static String ENABLE_TRAIN_MODEL_NAME;
    private static Button btnStartRecord;
    private static Button btnContinueRecord;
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
    private static MyClassifierModel model;
    private static String[] indexToLabel;
    private static ScheduledThreadPoolExecutor executor;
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

//        // 实例化模型 接口模型
//        try {
//            model = MyClassifierModel.newInstance(context);
//        } catch (IOException e) {
//            throw new RuntimeException(e);
//        }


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
        btnContinueRecord = findViewById(R.id.continueRecord);
        btnModelTrain = findViewById(R.id.modelTrain);

        sprSelectModel = findViewById(R.id.select_model);
        customSpinnerAdapter = new CustomSpinnerAdapter(context, modelFile);
//        arrayAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, strings);
//        arrayAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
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
                combinationModel = new CombinationModel(context, BASE_MODEL_NAME, ENABLE_TRAIN_MODEL_NAME, CKPTFile);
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


        // 模型资源分配 设置模型的时候用；
//        Model.Options options;
//        CompatibilityList compatList = new CompatibilityList();
//
//        if(compatList.isDelegateSupportedOnThisDevice()){
//            // if the device has a supported GPU, add the GPU delegate
//            options = new Model.Options.Builder().setDevice(Model.Device.GPU).build();
//        } else {
//            // if the GPU is not supported, run on 4 threads
//            options = new Model.Options.Builder().setNumThreads(2).build();
//        }

        btnStartRecord.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (combinationModel!=null){
                    if (mIsRecording) {
                        stopRecording();
                        btnStartRecord.setText("开始测试");
                        btnStartRecord.setBackgroundColor(Color.rgb(103,80,164));
                    } else {
//                    startRecording();
                        continueRecording();
                        btnStartRecord.setText("停止测试");
                        btnStartRecord.setBackgroundColor(Color.rgb(255,10,10));
                    }
                }else {
                    CustomCommonUtils.showCustomToast(context,"没有模型，请去训练一个!");

                }
            }
        });

        btnContinueRecord.setText("播放");
        btnContinueRecord.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
//                CustomCommonUtils.showCustomToast(context,"没有东西播放咯，嘿嘿嘿!!!");
                File[] listFiles = new File(getExternalFilesDir("audioFile"), "wavFile").listFiles();
                String absolutePath = listFiles[0].getAbsolutePath();
                Log.e("check","absolutePath ----->"+absolutePath);
                float[] floats = CustomAudioRecord.readWavFile(absolutePath);
                float[][] inputdata = new float[1][];
                inputdata[0]=floats;
                float[] infer = combinationModel.infer(inputdata);
                Log.e("check","infer -----> "+infer[0]);
                Log.e("check","infer -----> "+infer[1]);
                Log.e("check","infer -----> "+infer[2]);
//                try {
//                    CustomAudioRecord.playWav(absolutePath);
//                } catch (IOException e) {
//                    throw new RuntimeException(e);
//                }
            }
        });
    }

//
//    @SuppressLint("MissingPermission")
//    private void startRecording() {
//        audioRecord = new AudioRecord(MediaRecorder.AudioSource.MIC,
//                SAMPLE_RATE_IN_HZ, IN_CHANNEL_CONFIG, AUDIO_FORMAT, AUDIO_BUFFER_SIZE*2);
//        audioRecord.startRecording();
//        mIsRecording = true;
//        CustomCommonUtils.showToast(context,"正在录制中......");
//        new Thread(new Runnable() {
//            @Override
//            public void run() {
////                录音
//                float[][] inputData = recordAudio();
//
////                // 模型推理
////                float[] result_per = tfliteInfer(inputData, outputData)[0];
////                int maxIndex = CustomCommonUtils.findMaxIndex(result_per);
//
//                String result = modelInference(model,inputData,context);
////                结果显示
//                resultView.setText(result);
////                tflite.close();
//            }
//        }).start();
//
//    }
//
//    // 录制音频
//    private float[][] recordAudio() {
//        // 录制2.5秒音频
//        floatBuffer = new float[AUDIO_BUFFER_SIZE];
//        long startTime = System.currentTimeMillis();
//        while (mIsRecording) {
//            int numSamplesRead = audioRecord.read(audioBuffer, 0, audioBuffer.length);
////            if (numSamplesRead == AudioRecord.ERROR_INVALID_OPERATION ||
////                    numSamplesRead == AudioRecord.ERROR_BAD_VALUE) {
////                continue;
////            }
//            for (int i = 0; i < numSamplesRead; i++) {
//                floatBuffer[i] = (float) audioBuffer[i] / Short.MAX_VALUE;
//            }
//            long currentTime = System.currentTimeMillis();
//            if (currentTime - startTime >= RECORD_DURATION_MS) {
//                btnStartRecord.setText("开始录音");
//                btnStartRecord.setBackgroundColor(Color.rgb(103,80,164));
//                stopRecording();
//                break;
//            }
//        }
//
//        float[][] inputData = new float[1][floatBuffer.length];
//        inputData[0]=floatBuffer;
//
//        // 写pcm文件
//        pcmFile = new File(getExternalFilesDir(Environment.DIRECTORY_MUSIC), "audioRecord.pcm");
//        CustomCommonUtils.toPcm(audioBuffer,pcmFile);
//
//        return inputData;
//    }

    // 录制音频 测试模型
    @SuppressLint("MissingPermission")
    private void continueRecording() {
//        初始化录音
        floatBuffer = new float[AUDIO_BUFFER_SIZE];
        audioRecord = new AudioRecord(MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE_IN_HZ, IN_CHANNEL_CONFIG, AUDIO_FORMAT, AUDIO_BUFFER_SIZE*2);
        audioRecord.startRecording();
        mIsRecording = true;
        CustomCommonUtils.showCustomToast(context,"正在录制中......");
        new Thread(new Runnable() {
            @Override
            public void run() {
                executor = new ScheduledThreadPoolExecutor(1);
                executor.scheduleAtFixedRate(task, 0, 1500, TimeUnit.MILLISECONDS);
            }
        }).start();

    }

    // 停止录音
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

    private void classifyRecord(){
        audioBuffer = new short[AUDIO_BUFFER_SIZE];
        int read = audioRecord.read(audioBuffer, 0, audioBuffer.length);
        Log.e("Check", String.valueOf(read));
        for (int i = 0; i < read; i++) {
            floatBuffer[i] = (float) audioBuffer[i] / Short.MAX_VALUE;
        }

        float[][] inputData = new float[1][floatBuffer.length];
        inputData[0]=floatBuffer;
        float[] infer = combinationModel.infer(inputData);
//        String result = modelInference(model,inputData);
        // 找出最大值和索引值;
        int maxIndex = 0;
        float maxValue = infer[0];
        for (int i = 1; i < infer.length; i++) {
            if (infer[i] > maxValue){
                maxValue = infer[i];
                maxIndex = i;
            }
        }
//        结果显示
        resultView.setText(indexToLabel[maxIndex]+" : "+maxValue);
//                tflite.close();
    }


    /**
     * 模型预测 模型接口模式
     */
    public static String modelInference(MyClassifierModel model,float[][] inputData){

        TensorBuffer inputBuffer = TensorBuffer.createFixedSize(new int[]{1, inputData[0].length}, DataType.FLOAT32);
        inputBuffer.loadArray(inputData[0]);

        MyClassifierModel.Outputs outputs = model.process(inputBuffer);

        //  排序
        List<Category> categories = outputs.getCustomAsCategoryList();
        Comparator<Category> categoryComparator = new Comparator<Category>() {
            @Override
            public int compare(Category c1, Category c2) {
                return Double.compare(c2.getScore(), c1.getScore());
            }
        };
        List<Category> sortedCategories = new ArrayList<>(categories);
        Collections.sort(sortedCategories, categoryComparator);

        // 取出第一个
        Category category = sortedCategories.get(0);
        String label = category.getLabel();
        float score = category.getScore();
        return label+" : "+score;
    }

    @Override
    protected void onResume() {
        super.onResume();

        // 重新获取数据
//        modelFile = trainedModelDir.list();

        String[] modelFileList = trainedModelDir.list();
        modelFile = new ArrayList<>();
        for (int i = 0; i < modelFileList.length; i++) {
            modelFile.add(modelFileList[i]);
        }
        customSpinnerAdapter = new CustomSpinnerAdapter(context, modelFile);
//        arrayAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, strings);
//        arrayAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sprSelectModel.setAdapter(customSpinnerAdapter);
        // 创建一个新的Adapter并设置给Spinner
//        arrayAdapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, modelFile);
//        arrayAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
//        sprSelectModel.setAdapter(arrayAdapter);

        // 刷新Spinner，重新显示数据
        customSpinnerAdapter.notifyDataSetChanged();
    }
}