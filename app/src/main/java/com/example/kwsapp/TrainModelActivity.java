package com.example.kwsapp;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.method.ScrollingMovementMethod;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.kwsapp.model.EmbedingModel;
import com.example.kwsapp.utils.CustomCommonUtils;
import com.example.kwsapp.utils.CustomLabelCode;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TrainModelActivity extends AppCompatActivity {

    private static ArrayAdapter arrayAdapter;
    private static Button btnSelectFile;
    private static Button btnCollectSimple;
    private static Button btnStartTrain;
    private static TextView keywordView;
    private static TextView showFlieSelectView;
    private static TextView showTrainResultView;
    private static TextView showResultView;
    private static Spinner sprSelectModel;
    private static String MODEL_FILE;
    private static Context context;
    private static File trainDir;
    private static File wavDir;
    private static File baseModelDir;
    private static String BACKGROUND_NOISE = "background_noise";
    private static String SILENCE = "silence";
    private static String customKeyword;
    private static int CLASS_NUM = 3;
    static List<String> selectFileList;
    private Handler mHandler = new Handler();
    private static EmbedingModel embedingModel;
    private static boolean isTraining = false;
    private static String[] modelFile;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.train_model_main);
        context = this;

        trainDir = context.getExternalFilesDir("trainingDataSet");
        baseModelDir = context.getExternalFilesDir("baseModel");
        wavDir = new File(context.getExternalFilesDir("audioFile"), "wavFile");

        btnCollectSimple = findViewById(R.id.collect_simple);
        btnSelectFile = findViewById(R.id.selectfile);
        btnStartTrain = findViewById(R.id.start_train_model);
        showFlieSelectView = findViewById(R.id.show_filelist);
        keywordView = findViewById(R.id.show_keyword);

        btnCollectSimple.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(TrainModelActivity.this, AudioCollectActivity.class);
                // 启动目标活动
                startActivity(intent);
            }
        });

        showFlieSelectView.setMovementMethod(ScrollingMovementMethod.getInstance());
        showTrainResultView = findViewById(R.id.show_train_result);
        showTrainResultView.setMovementMethod(ScrollingMovementMethod.getInstance()); // 可滚动
        showTrainResultView.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {

            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {

            }

            @Override
            public void afterTextChanged(Editable s) {
                // 自动滚动到底部
                int offset = showTrainResultView.getLineCount() * showTrainResultView.getLineHeight() - showTrainResultView.getHeight()-10;
                if (offset>0) {
                    showTrainResultView.scrollTo(0,offset);
                }
            }
        });

        showResultView = findViewById(R.id.show_train_progress);

//        Log.e("check","s1++++++++++++++++++:\n"+listenText);
        btnSelectFile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(TrainModelActivity.this, MultiChoiceListActivity.class);
                // 启动目标活动，传递请求值， 可尝试用registerForActivityResult方法
                startActivityForResult(intent,0);
            }
        });

        modelFile = baseModelDir.list();
        sprSelectModel = findViewById(R.id.selectModel);
        arrayAdapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, modelFile);
        arrayAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sprSelectModel.setAdapter(arrayAdapter);
        sprSelectModel.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                MODEL_FILE = modelFile[position];
                Log.e("check",MODEL_FILE);
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {

            }
        });
        // 模型训练
        btnStartTrain.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // 检验已选文件
                if (filterSelectFile(selectFileList)) {
                    if (!isTraining){
//                    Log.e("check","33333333: "+ selectFileList.get(0));

                        isTraining = true;
                        btnStartTrain.setText("正在训练");
                        btnStartTrain.setBackgroundColor(Color.rgb(255, 10, 10));
                        showResultView.setText("模型正在训练中，请等待。");

                        customKeyword = (String) keywordView.getText();
                        Log.e("check","customKeyword: "+customKeyword);
                        // 判断文件夹是否存在
                        File customFolder = new File(trainDir, customKeyword);
                        deleteFolder(customFolder);
                        customFolder.mkdirs();

                        // 拷贝选择后的唤醒词文件到训练文件目录下
                        try {
                            for (String fileBaseName : selectFileList) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    File labelDir = new File(trainDir, customKeyword);
                                    Files.copy(
                                            Paths.get((new File(wavDir, fileBaseName)).toURI()),
                                            Paths.get((new File(labelDir, fileBaseName)).toURI()),
                                            StandardCopyOption.REPLACE_EXISTING);
                                }
                            }
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }

                        new Thread(new Runnable() {
                            @Override
                            public void run() {
                                trainModel();
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        btnStartTrain.setText("训练模型");
                                        btnStartTrain.setBackgroundColor(Color.rgb(103,80,164));
                                        showResultView.setText("模型训练完成，已保存!");
                                        CustomCommonUtils.showCustomToast(context,"模型正在训练中，请等待。");
                                    }
                                });
                            }
                        }).start();
                    }
                }
            }
        });
    }
    public static void trainModel(){
        embedingModel = EmbedingModel.create(context, MODEL_FILE);
        String[] indexToLabel = getIndexToLabel(customKeyword);
        Log.e("check", String.valueOf(indexToLabel.length));
        Map<String, String[]> fileAbsPathAndLabel = getFileAbsPathAndLabel(indexToLabel);
        String[] audioFiles = fileAbsPathAndLabel.get("files");
        String[] labels = fileAbsPathAndLabel.get("labels");
        Log.e("check", "files1: " + audioFiles[0] + "\nfiles4: " + audioFiles[1]);
        Log.e("check", "labels1: " + labels[0] + "\nlabels4: " + labels[1]);

        // 转换标签
        CustomLabelCode convertor = CustomLabelCode.fit(indexToLabel);
        float[] audiolabels = convertor.convertDigitCode(labels);
//                           Log.e("check",String.valueOf(audiolabels[3]));

        // 模型训练
        embedingModel.train(audioFiles, audiolabels, 100, 64);

        // 保存权重
        File outputFile = new File(context.getExternalFilesDir("modelCKPT"),
                customKeyword +"_"+ MODEL_FILE.split("[.]")[0]+ ".ckpt");
        embedingModel.save(outputFile);

        // 关闭模型
        embedingModel.close();
        embedingModel = null;

        // 训练完成
        isTraining = false;
    }

    public static void deleteFolder(File folder) {
        if (folder.exists()) {
            File[] listFiles = folder.listFiles();
            if (listFiles!=null){
                for (File listFile : listFiles) {
                    if (listFile.isDirectory()) {
                        deleteFolder(listFile);
                    }else {
                        listFile.delete();
                    }
                }
            }
            folder.delete();
        }
    }

    private static boolean filterSelectFile(List<String> selectFileList){
        if (selectFileList==null){
            CustomCommonUtils.showCustomToast(context,"请选择唤醒文件!");
            return false;
        }
        if (selectFileList.size()<5){
            CustomCommonUtils.showCustomToast(context,"当前已选文件数量不足5个,请重新选择!");
            return false;
        }
        String prefix = selectFileList.get(0).split("[_]")[0];
        Log.e("check","prefix: "+prefix);
        for (String s : selectFileList) {
            String sub = s.split("[_]")[0];
            Log.e("check","sub: "+sub);
            if (!sub.equals(prefix)){
                CustomCommonUtils.showCustomToast(context,"当前已选文件唤醒词不一致,请重新选择!");
                return false;
            }
        }
        return true;
    }
    private void test(){
        String[] list = trainDir.list();
        String absoluteLabelPath = new File(trainDir, list[2]).getAbsolutePath();
        String[] wavList = new File(absoluteLabelPath).list();
        String absolutePath = new File(absoluteLabelPath, "bg_2023.wav").getAbsoluteFile().getAbsolutePath();

        Log.e("check","total: "+absolutePath);
        float[] floats = CustomCommonUtils.readWavFile(absolutePath);
        Log.e("check","total: "+floats.length);
    }
    /**
     * 跳转页面选择文件后返回文件名
     */
    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if(requestCode==0 && resultCode==Activity.RESULT_OK){
            Bundle bundle = data.getExtras();
            selectFileList = bundle.getStringArrayList("data");
            StringBuffer stringBuffer = new StringBuffer();
            for (String sf : selectFileList) {
                stringBuffer.append(sf+"\n");
            }
            showFlieSelectView.setText(stringBuffer);
            keywordView.setText(selectFileList.get(1).split("[_]")[0]);
        }
    }

    /**
     * 获取 分类标签
     */
    private static String[] getIndexToLabel(String customKeyword){
        String[] indexToLabel = new String[3];
        indexToLabel[0] = BACKGROUND_NOISE;
        indexToLabel[1] = SILENCE;
        indexToLabel[2] = customKeyword;
//        File[] listFiles = trainDir.listFiles();
//        for (File file : listFiles) {
//            if(file.isDirectory()){
//                labels.add(file.getName());
//            }
//        }
//        String[] indexToLabel = labels.toArray(new String[0]);
        return indexToLabel;
    }


    static void listFiles(File file,ArrayList<String> fileList,ArrayList<String> labelArray,String label){
        if (file.isDirectory()){
            File[] files = file.listFiles();
            if (files!=null){
                for (File subFile : files) {
                    listFiles(subFile,fileList,labelArray,label);
                }
            }
        }else {
            if(file.getName().endsWith(".wav")){
                fileList.add(file.getAbsolutePath());
                labelArray.add(label);
//                Log.e("check","label-----:  "+label+"\nfile-----:  "+file.getAbsolutePath());
            }
        }
    }

    /**
     * 获取Map 里面存了 文件列表 和 标签列表
     */
    private static Map<String, String[]> getFileAbsPathAndLabel(String[] indexToLabel){
        ArrayList<String> filePathArray = new ArrayList<>();
        ArrayList<String> labelArray = new ArrayList<>();
        for (String label : indexToLabel) {
            Log.e("check","label----- : "+label);
            File subDir = new File(trainDir, label);
            if (!subDir.exists()) {
                throw new RuntimeException(label+"; 文件不存在。");
            }
            File[] fileList = subDir.listFiles();
            if (fileList==null){
                throw new RuntimeException(label+"; 文件为空。");
            }
            for (File file : fileList) {
                listFiles(file,filePathArray,labelArray,label);
            }
        }

        String[] fileList = filePathArray.toArray(new String[0]);
        String[] labelList = labelArray.toArray(new String[0]);
        Map<String, String[]> hashMap = new HashMap<>();
        hashMap.put("files",fileList);
        hashMap.put("labels",labelList);
        return hashMap;
    }

//    private static void trainModel(Context context,String[] inputFiles,float[] inputLabels,int epochs,int batchSize){
//        try (Interpreter interpreter = new Interpreter(CustomCommonUtils.loadModelFile(context, MODEL_FILE))){
//            // init parameter
//            int NUM_EPOCHS = 100;
//            int BATCH_SIZE = batchSize;
//            int NUM_TRAININGS = inputLabels.length;
//            int TOTAL_SIMPLE = 40000;
//            int NUM_BATCHES = NUM_TRAININGS / BATCH_SIZE;
//            Log.e("check", "total_num: "+NUM_TRAININGS);
//
//            // To do audio read
//            List<FloatBuffer> trainAudioBatches = new ArrayList<>(NUM_BATCHES+1);
//            List<FloatBuffer> trainLabelBatches = new ArrayList<>(NUM_BATCHES+1);
//            if (NUM_BATCHES>0){
//                for (int i = 0; i < NUM_BATCHES; ++i) {
//                    FloatBuffer trainAudios = ByteBuffer.allocateDirect(BATCH_SIZE * TOTAL_SIMPLE * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
//                    FloatBuffer trainLabels = ByteBuffer.allocateDirect(BATCH_SIZE * 1 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
//
//                    // Fill the audio data values...
//                    for (int j = i*BATCH_SIZE; j < i*BATCH_SIZE+BATCH_SIZE; j++) {
//                        float[] floats = CustomCommonUtils.readWavFile(inputFiles[j]);
//                        trainAudios.put(floats);
//                        trainLabels.put(inputLabels[j]);
//                    }
//                    trainAudioBatches.add((FloatBuffer) trainAudios.rewind());
//                    trainLabelBatches.add((FloatBuffer) trainLabels.rewind());
//
//                }
//            }
//            int residueAudioNum = 0;
//
//            // 剩余的继续加入
//            if (NUM_BATCHES==0){
//                residueAudioNum = NUM_TRAININGS;
//            }else {
//                residueAudioNum = NUM_TRAININGS - BATCH_SIZE * NUM_BATCHES;
//            }
//            FloatBuffer residueAudios = ByteBuffer.allocateDirect(residueAudioNum * TOTAL_SIMPLE * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
//            FloatBuffer residueLabels = ByteBuffer.allocateDirect(residueAudioNum * 1 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
//            if (residueAudioNum>0) {
//                for (int i = NUM_BATCHES*BATCH_SIZE; i < NUM_BATCHES*BATCH_SIZE+residueAudioNum; i++) {
//                    // 音频
//                    float[] floats = CustomCommonUtils.readWavFile(inputFiles[i]);
//                    inputFiles[i]=null;
//                    residueAudios.put(floats);
//                    // 标签
//                    residueLabels.put(inputLabels[i]);
//                }
//            }
//            trainAudioBatches.add((FloatBuffer) residueAudios.rewind());
//            trainLabelBatches.add((FloatBuffer) residueLabels.rewind());
//
//            inputFiles = null;
//            inputLabels = null;
//
//            // To do train model
//            float[] losses = new float[NUM_EPOCHS];
//            float[] acces = new float[NUM_EPOCHS];
//            for (int epoch = 0; epoch < NUM_EPOCHS; ++epoch) {
//                FloatBuffer loss = null;
//                FloatBuffer acc = null;
//                for (int batchIdx = 0; batchIdx < NUM_BATCHES+1; ++batchIdx) {
//                    Map<String, Object> inputs = new HashMap<>();
//
//                    FloatBuffer audioBuffer = trainAudioBatches.get(batchIdx);
//                    audioBuffer.rewind();
//                    int audioBufferRemaining = audioBuffer.remaining();
//                    float[] audioData = new float[audioBufferRemaining];
//                    audioBuffer.get(audioData);
//                    float[][] audioData2D = new float[NUM_TRAININGS][TOTAL_SIMPLE];
//                    int index = 0;
//                    for (int i = 0; i < NUM_TRAININGS; i++) {
//                        // 使用 System.arraycopy() 方法进行复制
//                        System.arraycopy(audioData, index, audioData2D[i], 0, TOTAL_SIMPLE);
//                        index += TOTAL_SIMPLE;
//                    }
//
//                    FloatBuffer labelBuffer = trainLabelBatches.get(batchIdx);
//                    labelBuffer.rewind();
//                    int labelBufferRemaining = labelBuffer.remaining();
//                    float[] labelData = new float[labelBufferRemaining];
//                    labelBuffer.get(labelData);
//
//                    inputs.put("x", audioData2D);
//                    inputs.put("y", labelData);
//
//                    Map<String, Object> outputs = new HashMap<>();
//                    loss = FloatBuffer.allocate(1);
//                    acc = FloatBuffer.allocate(1);
//                    outputs.put("loss", loss);
//                    outputs.put("accuracy", acc);
//
//                    interpreter.runSignature(inputs, outputs, "train");
//
//                    if (batchIdx == NUM_BATCHES - 1) {
//                        losses[epoch] = loss.get(0);
//                        acces[epoch] = acc.get(0);
//                    };
//
//                }
//                if (((epoch + 1) % 10 == 0)||(epoch == NUM_EPOCHS)) {
//                    Log.e("score",
//                            "Finished " + (epoch + 1) + " epochs, current loss: " + loss.get(0)
//                                    + ", current accuracy: "+acc.get(0)
//                    );
//                }
//            }
//
//            // To do save
//            // Export the trained weights as a checkpoint file.
//            File outputFile = new File(context.getExternalFilesDir("modelCKPT"), MODEL_FILE.split("[.]")[0]+".ckpt");
//            Map<String, Object> inputs = new HashMap<>();
//            inputs.put("checkpoint_path", outputFile.getAbsolutePath());
//            Map<String, Object> outputs = new HashMap<>();
//            interpreter.runSignature(inputs, outputs, "save");
//
//            // 关闭
//            interpreter.close();
//            CustomCommonUtils.showCustomToast(context,"训练完成，已保存。");
//        } catch (IOException e) {
//            throw new RuntimeException(e);
//        }
//    }
}