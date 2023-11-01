package com.example.kwsapp;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.method.ScrollingMovementMethod;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.kwsapp.model.BaseModel;
import com.example.kwsapp.model.EnableTrainModel;
import com.example.kwsapp.utils.CustomCommonUtils;
import com.example.kwsapp.utils.CustomLabelCode;
import com.example.kwsapp.utils.audioUtils.CustomAudioRecord;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;

import org.tensorflow.lite.DataType;
import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.schema.Tensor;
import org.tensorflow.lite.support.tensorbuffer.TensorBuffer;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class TrainModelActivity extends AppCompatActivity {

    private static ArrayAdapter arrayAdapter;
    private static Button btnSelectFile;
    private static Button btnCollectSimple;
    private static Button btnStartTrain;
    private static TextView keywordView;
    private static TextView showFlieSelectView;
    private static TextView showTrainResultView;
    private static TextView showResultView;
    private static LineChart lineChart;
    private static EditText editEpochs;
    private static Spinner sprSelectModel;
    private static String MODEL_FILE = "baseModel.tflite";
    private static String AUG_MODEL_FILE = "audioAugment.tflite";
    private static String ENABLE_MODEL_FILE;
    private static Context context;
    private static File trainDir;
    private static File wavDir;
    private static String NOISE = "noise";
    private static String OTHER_KW = "otherKeyword";
    private static String KEYWORD;
    private static String customKeyword;
    private static int CLASS_NUM = 3;
    static List<String> selectFileList;
    private static EnableTrainModel embedingModel;
    private static boolean isTraining = false;
    private static String[] modelFile;
    private static int feature_cnt = 128;
    private static int auged_size = 40000;
    private static  int batchSize = 64;
    private static String NOISE_FEATURE_FILE = "noise_feature.bin";
    private static String BGN_WAV_FILE = "bgn_wav.bin";
    private static String OTHER_KW_FEATURE_FILE = "otherKeyword_feature.bin";
    private static String TRAIN_DIR_NAME = "trainDatasets";

    private static List<Entry> lossEntries;
    private static List<Entry> accEntries;
    private static Map<String, float[]> history;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.train_model_main);
        context = this;

//        trainDir = context.getExternalFilesDir("trainingDataSet");
//        baseModelDir = context.getExternalFilesDir("baseModel");

        wavDir = new File(context.getExternalFilesDir("audioFile"), "wavFile");

        if (!wavDir.exists()){
            wavDir.mkdirs();
        }
//
        editEpochs = findViewById(R.id.edit_epochs);
        btnCollectSimple = findViewById(R.id.collect_simple);
        btnSelectFile = findViewById(R.id.selectfile);
        btnStartTrain = findViewById(R.id.start_train_model);
        showFlieSelectView = findViewById(R.id.show_filelist);
        keywordView = findViewById(R.id.show_keyword);
        lineChart = findViewById(R.id.line_chart);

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

        btnSelectFile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(TrainModelActivity.this, MultiChoiceListActivity.class);
                // 启动目标活动，传递请求值， 可尝试用registerForActivityResult方法
                startActivityForResult(intent,0);
            }
        });

        try {
              modelFile = context.getAssets().list("model");
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        sprSelectModel = findViewById(R.id.select_train_Model);
        arrayAdapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, modelFile);
        arrayAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sprSelectModel.setAdapter(arrayAdapter);
        sprSelectModel.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                ENABLE_MODEL_FILE = modelFile[position];
                Log.e("check",ENABLE_MODEL_FILE);
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {

            }
        });
        // 模型训练
        btnStartTrain.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                train_model_bin();
            }
        });
    }

    private void train_model_file(){
        // 检验已选文件
        if (filterSelectFile(selectFileList)) {
            if (!isTraining){
                // Log.e("check","33333333: "+ selectFileList.get(0));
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
                        start_trainModel_file();
                        // 将标签写入文件

                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                btnStartTrain.setText("训练模型");
                                btnStartTrain.setBackgroundColor(Color.rgb(103,80,164));
                                showResultView.setText("模型训练完成，已保存!");
                            }
                        });
                    }
                }).start();
            }
        }
    }

    /**
     * 训练模型 当训练数据是获取Wav文件的时候
     * 用此方法
     */
    public static void start_trainModel_file(){
        embedingModel = new EnableTrainModel(context, MODEL_FILE);
        String[] indexToLabel = getIndexToLabel(customKeyword);
        Log.e("check", String.valueOf(indexToLabel.length));
        Map<String, String[]> fileAbsPathAndLabel = getFileAbsPathAndLabel(indexToLabel);
        String[] audioFiles = fileAbsPathAndLabel.get("files");
        String[] labels = fileAbsPathAndLabel.get("labels");
        Log.e("check", "files1: " + audioFiles[0] + "\nfiles2: " + audioFiles[1]);
        Log.e("check", "labels1: " + labels[0] + "\nlabels2: " + labels[1]);

        // 转换标签
        CustomLabelCode convertor = CustomLabelCode.fit(indexToLabel);
        float[] audiolabels = convertor.convertDigitCode(labels);
//                           Log.e("check",String.valueOf(audiolabels[3]));

        // 模型训练
        history = embedingModel.train(audioFiles, audiolabels, 100, 64);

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

    /**
     * 训练模型 当训练数据是获取二进制文件的时候
     * 用此方法
     */
    private void train_model_bin(){
        // 检验已选文件
        if (filterSelectFile(selectFileList)) {
            if (!isTraining){
                // Log.e("check","33333333: "+ selectFileList.get(0));
                isTraining = true;
                btnStartTrain.setText("正在训练");
                btnStartTrain.setBackgroundColor(Color.rgb(255, 10, 10));
                int epochs = Integer.valueOf(editEpochs.getText().toString());
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        // 训练数据并获取结果
                        history = start_trainModel_bin(epochs, batchSize);

                        // 画图
                        plotLineCharts(history);

                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                btnStartTrain.setText("训练模型");
                                btnStartTrain.setBackgroundColor(Color.rgb(103,80,164));
                                showResultView.setText("模型训练完成，已保存!");
                                CustomCommonUtils.showCustomToast(context,"模型训练完成，已保存!");
                            }
                        });
                    }
                }).start();
            }else {
                CustomCommonUtils.showCustomToast(context,"正在训练模型，请稍等。");
            }
        }

    }

    /**
     * 画分类后的图形
     */
    private static void plotLineCharts(Map<String,float[]> history){
        float[] losses = history.get("loss");
        float[] accs = history.get("acc");
        lossEntries = new ArrayList<>();
        accEntries = new ArrayList<>();
        for (int i = 0; i < losses.length; i++) {
            lossEntries.add(new Entry(i, losses[i]));
            accEntries.add(new Entry(i, accs[i]));
        }
        LineDataSet lossDataSet = new LineDataSet(lossEntries, "Loss");
        lossDataSet.setColor(Color.RED);
        lossDataSet.setDrawCircles(false);
        lossDataSet.setDrawCircleHole(false);
        lossDataSet.setLineWidth(2f);
        lossDataSet.setAxisDependency(YAxis.AxisDependency.LEFT);

        LineDataSet accDataSet = new LineDataSet(accEntries, "Acc");
        accDataSet.setColor(Color.BLUE);
        accDataSet.setDrawCircles(false);
        accDataSet.setDrawCircleHole(false);
        accDataSet.setLineWidth(2f);
        accDataSet.setAxisDependency(YAxis.AxisDependency.RIGHT);

        LineData lineData = new LineData(lossDataSet, accDataSet);

        lineChart.setData(lineData);
        lineChart.invalidate();

        Legend legend = lineChart.getLegend();
        legend.setVerticalAlignment(Legend.LegendVerticalAlignment.TOP);
        legend.setHorizontalAlignment(Legend.LegendHorizontalAlignment.CENTER);
        legend.setOrientation(Legend.LegendOrientation.HORIZONTAL);
        legend.setDrawInside(false);
        legend.setXEntrySpace(7f);
        legend.setYEntrySpace(0f);
        legend.setYOffset(10f);

        YAxis leftYAxis = lineChart.getAxisLeft();
        YAxis rightYAxis = lineChart.getAxisRight();
        leftYAxis.setAxisMinimum(-0.1f);
        rightYAxis.setAxisMinimum(-0.1f);
        leftYAxis.setAxisMaximum(1.1f);
        rightYAxis.setAxisMaximum(1.1f);

        XAxis xAxis = lineChart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
    }

    /**
     * 训练模型 当训练数据是二进制文件获取的时候
     * 用此方法
     */
    public Map<String, float[]> start_trainModel_bin(int epochs, int batchSize){
        embedingModel = new EnableTrainModel(context, ENABLE_MODEL_FILE);
        String[] indexToLabel = getIndexToLabel(KEYWORD);
        Log.e("check", String.valueOf(indexToLabel.length));

        Map<String, float[][]> audioDataAndLabel = getAudioDataAndLabel(indexToLabel);

        float[][] audiosFeatures = audioDataAndLabel.get("audios_feature");
        float[][] audiosLabels = audioDataAndLabel.get("audios_labels");
        for (int i = 0; i < 25; i++) {
            Log.e("check","floatsDataArray---label  -  :  "+ i +" : "+audiosFeatures[i][77]+" - "+audiosLabels[i][0]);
        }
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                showResultView.setText("模型正在训练中，请等待。");
            }
        });

        // 模型训练
        Map<String, float[]> historyResult = embedingModel.train(audiosFeatures, audiosLabels, epochs, batchSize);

        // 保存权重
        File outputFile = new File(context.getExternalFilesDir("modelCKPT"),
                KEYWORD +"_"+ ENABLE_MODEL_FILE.split("[.]")[0]+ ".ckpt");

        embedingModel.save(outputFile);

        // 关闭模型
        embedingModel.close();
        embedingModel = null;

        // 将标签写入文件
        String labelOutputFile = new File(context.getExternalFilesDir("modelLabels"),
                KEYWORD +"_"+ ENABLE_MODEL_FILE.split("[.]")[0]+ ".bin").getAbsolutePath();
        CustomCommonUtils.writeStringArrayToFile(indexToLabel,labelOutputFile);
        // 训练完成
        isTraining = false;

        return historyResult;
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

    /**
     * 检验选择的文件
     */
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

    /**
     * 跳转页面选择文件后返回文件名
     */
    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if(requestCode==0 && resultCode==Activity.RESULT_OK){
            Bundle bundle = data.getExtras();
            selectFileList = bundle.getStringArrayList("data");
            if (selectFileList.size()!=0) {
                StringBuffer stringBuffer = new StringBuffer();
                for (String sf : selectFileList) {
                    stringBuffer.append(sf+"\n");
                }
                KEYWORD = selectFileList.get(0).split("[_]")[0];
                showFlieSelectView.setText(stringBuffer);
                keywordView.setText(KEYWORD);
            }
        }
    }

    /**
     * 获取 分类标签
     */
    private static String[] getIndexToLabel(String customKeyword){
        String[] indexToLabel = new String[3];
        indexToLabel[0] = NOISE;
        indexToLabel[1] = OTHER_KW;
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
     * 处理数据,从文件中读取训练特征数据
     * 从选择的Wav文件输入到模型得出特征数据
     * 合并后打乱
     */
    private Map<String, float[][]> getAudioDataAndLabel(String[] indexToLabel){
        HashMap<String, float[][]> map = new HashMap<>();
        AssetManager assetManager = context.getAssets();
        try {
            InputStream noiseBin = assetManager.open(TRAIN_DIR_NAME + "/" + NOISE_FEATURE_FILE);
            float[] noiseFloatsFlatten = CustomAudioRecord.readWavFileBin(noiseBin);

            InputStream silenceBin = assetManager.open(TRAIN_DIR_NAME + "/" + OTHER_KW_FEATURE_FILE);
            float[] silenceFloatsFlatten = CustomAudioRecord.readWavFileBin(silenceBin);

            InputStream bgnWavBin = assetManager.open(TRAIN_DIR_NAME + "/" + BGN_WAV_FILE);
            float[] bgnFloatsFlatten = CustomAudioRecord.readWavFileBin(bgnWavBin);

            Log.e("check","silenceAudioNum +++ : "+silenceFloatsFlatten.length);

            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    showResultView.setText("正在处理数据。。。");
                }
            });

            // data process
            int sliceNum = feature_cnt;
            ArrayList<float[]> floatsDataArray = new ArrayList<float[]>();
            ArrayList<String> labelsArray = new ArrayList<String>();

            // 1. noise data process
            int startIndex = 0;
            while (startIndex < noiseFloatsFlatten.length){
                int endIndex = Math.min(startIndex+sliceNum, noiseFloatsFlatten.length);
                float[] subfloats = new float[endIndex - startIndex];
                System.arraycopy(noiseFloatsFlatten,startIndex,subfloats,0,endIndex-startIndex);
                floatsDataArray.add(subfloats);
                labelsArray.add(NOISE);
                startIndex=endIndex;
            }

            int size = floatsDataArray.size();
            Log.e("check","size +++ : "+size);

            // 2. other keyword data process
            startIndex = 0;
            while (startIndex < silenceFloatsFlatten.length){
                int endIndex = Math.min(startIndex+sliceNum, silenceFloatsFlatten.length);
                float[] subfloats = new float[endIndex - startIndex];
                System.arraycopy(silenceFloatsFlatten,startIndex,subfloats,0,endIndex-startIndex);
                floatsDataArray.add(subfloats);
                labelsArray.add(OTHER_KW);
                startIndex=endIndex;
            }

            int size2 = floatsDataArray.size();
            Log.e("check","size2 +++ : "+size2);



            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    showResultView.setText("正在增强数据。。。");
                }
            });
            // 3.customKeyword process
            // 数据增强
            // 导入增强模型
            Interpreter augModel = new Interpreter(BaseModel.loadModelFile(context, AUG_MODEL_FILE));

            // 导入提取特征模型
            BaseModel baseModel = new BaseModel(context, MODEL_FILE, feature_cnt);

            float[][] input1 = new float[1][auged_size];
            float[][] input2 = new float[1][auged_size];

            Random random = new Random();
            for (int i = 0; i < 300; i++) {
                // 随机选取 样本
                int index = random.nextInt(selectFileList.size());
                String wavFilePath = new File(wavDir, selectFileList.get(index)).getAbsolutePath();
                float[] audiofloats = CustomAudioRecord.readWavFile(wavFilePath);
                input1[0] = audiofloats;

                // 随机选取 背景噪声
                int index2 = random.nextInt(bgnFloatsFlatten.length/auged_size);
                float[] bgnfloats = new float[auged_size];
                System.arraycopy(bgnFloatsFlatten,index2*auged_size,bgnfloats,0,auged_size);
                input2[0] = bgnfloats;

                // 输出
                float[][] output = new float[1][auged_size];

                // 定义增强模型输入
                Object[] inputs = {input1, input2};
                // 定义增强模型输出
                Map<Integer, Object> outputs = new HashMap<>();
                outputs.put(0, output);
                // 得到输出
                augModel.runForMultipleInputsOutputs(inputs, outputs);

                // 得到输出后跑基础模型得到 keyword 特征
                float[][] infer = baseModel.infer(output);

                // 加入到数组里面
                floatsDataArray.add(infer[0]);
                labelsArray.add(KEYWORD);

            }
            // 关闭模型
            augModel.close();
            baseModel.close();


//            // 3.customKeyword process
//            // 跑模型得出 keyword 特征
//            BaseModel baseModel = new BaseModel(context, MODEL_FILE, output_cnt);
//            //  ArrayList<float[]> keywordWavArray = new ArrayList<>();
//            float[][] audio = new float[1][40000];
//
//            for (String file : selectFileList) {
//                String subFileAbsPath = new File(wavDir, file).getAbsolutePath();
//                Log.e("check","- file:"+subFileAbsPath);
//                float[] floats = CustomAudioRecord.readWavFile(subFileAbsPath);
//                audio[0] = floats;
//                Log.e("check","floatsDataArray +++ : "+audio[0][20000] +" " + KEYWORD);
//                float[][] infer = baseModel.infer(audio);
//                Log.e("check","infer +++ : "+infer[0].length + " - " +infer[0][55]+" " + KEYWORD);
//                floatsDataArray.add(infer[0]);
//                labelsArray.add(KEYWORD);
//                Log.e("check","----------------------------------------------");
//            }
//            Log.e("check","---keyword:  "+labelsArray.get(labelsArray.size()-1));
//            Log.e("check","---SimpleLegth:  "+labelsArray.size());
//            // 关闭模型
//            baseModel.close();




            // 打乱数组
            long seed = System.nanoTime();
            Collections.shuffle(floatsDataArray,new Random(seed));
            Collections.shuffle(labelsArray,new Random(seed));

            Log.e("check","---keyword:  "+labelsArray.get(labelsArray.size()-1));
            Log.e("check","---SimpleLength:  "+labelsArray.size());


            float[][] audio_feature = new float[floatsDataArray.size()][];
            for (int i = 0; i < floatsDataArray.size(); i++) {
                audio_feature[i] = floatsDataArray.get(i);
            }

            CustomLabelCode convertor = CustomLabelCode.fit(indexToLabel);
            String[] labelList = labelsArray.toArray(new String[0]);
            float[][] audiolabels = convertor.convertDigitCode2D(labelList);

            Log.e("check","---audiolabels:  "+audiolabels[audiolabels.length-1][0]);
            Log.e("check","---audiolabelslength:  "+audiolabels.length);

            map.put("audios_feature",audio_feature);
            map.put("audios_labels",audiolabels);

        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        return map;
    }



    /**
     * 处理Wav文件，训练集为全为Wav文件时用这个
     * 返回：Map 存了文件路径和标签值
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
        //

        // 打乱
        long seed = System.nanoTime();
        Collections.shuffle(filePathArray,new Random(seed));
        Collections.shuffle(labelArray,new Random(seed));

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
    @Override
    public void onBackPressed() {
        // 获取Spinner对象
        Spinner spinner = findViewById(R.id.select_train_Model);

        // 执行刷新操作，例如重新设置Adapter或者重新加载数据源
        // 例如：
        // ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, newData);
        // spinner.setAdapter(adapter);

        // 调用父类的onBackPressed()方法，以确保返回操作正常执行
        super.onBackPressed();
}
}