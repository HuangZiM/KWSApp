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

import com.example.kwsapp.model.EmbeddingModel;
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

import org.tensorflow.lite.Interpreter;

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

public class ModelTrainActivity extends AppCompatActivity {

    private static ArrayAdapter arrayAdapter;
    private static Button btnSelectFile;
    private static Button btnCollectSimple;
    private static Button btnStartTrain;
    private static TextView keywordView;
    private static TextView showFileSelectView;
    private static TextView showTrainResultView;
    private static TextView showResultView;
    private static LineChart lineChart;
    private static EditText editEpochs;
    private static Spinner sprSelectModel;
    private static String MODEL_FILE = "embeddingModel.tflite";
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
    private static EnableTrainModel enableTrainModel;
    private static boolean isTraining = false;
    private static String[] modelFile;
    private static int feature_cnt = 128;
    private static int auged_size = 40000;
    private static  int batchSize = 64;
    private static String NOISE_FEATURE_FILE = "noise_feature.bin";
    private static String BGN_WAV_FILE = "bgn_wav.bin";
    private static String OTHER_KW_FEATURE_FILE = "otherKeyword_feature.bin";
    private static String TRAIN_DIR_NAME = "trainDatasets";
    private ArrayList<String> kw;
    private static List<Entry> lossEntries;
    private static List<Entry> accEntries;
    private static Map<String, float[]> history;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_train_model);
        context = this;

        wavDir = new File(context.getExternalFilesDir("audioFile"), "wavFile");

        if (!wavDir.exists()){
            wavDir.mkdirs();
        }

        editEpochs = findViewById(R.id.edit_epochs);
        btnCollectSimple = findViewById(R.id.collect_simple);
        btnSelectFile = findViewById(R.id.selectfile);
        btnStartTrain = findViewById(R.id.start_train_model);
        showFileSelectView = findViewById(R.id.show_filelist);
        keywordView = findViewById(R.id.show_keyword);
        lineChart = findViewById(R.id.line_chart);

        btnCollectSimple.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(ModelTrainActivity.this, AudioCollectActivity.class);
                // 启动目标活动
                startActivity(intent);
            }
        });

        showFileSelectView.setMovementMethod(ScrollingMovementMethod.getInstance());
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
                int offset = showTrainResultView.getLineCount() * showTrainResultView.getLineHeight() - showTrainResultView.getHeight();
                if (offset>0) {
                    showTrainResultView.scrollTo(0,offset);
                }
            }
        });

        showResultView = findViewById(R.id.show_train_progress);

        btnSelectFile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(ModelTrainActivity.this, MultiChoiceListActivity.class);
                // 启动目标活动，传递请求值，可尝试用registerForActivityResult方法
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

    /**
     * 训练模型 当训练数据是获取二进制文件的时候
     * 用此方法
     */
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
        // 实例化模型
        enableTrainModel = new EnableTrainModel(context, MODEL_FILE);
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
        history = enableTrainModel.train(audioFiles, audiolabels, 100, 64);

        // 保存权重
        File outputFile = new File(context.getExternalFilesDir("modelCKPT"),
                customKeyword +"_"+ MODEL_FILE.split("[.]")[0]+ ".ckpt");
        enableTrainModel.save(outputFile);

        // 关闭模型
        enableTrainModel.close();
        enableTrainModel = null;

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

                        // 完成后更改按钮状态
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                btnStartTrain.setText("训练模型");
                                btnStartTrain.setBackgroundColor(Color.rgb(90,115,255));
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
     * 画分类后的折现图
     * @param history 输入模型训练后的loss值和acc值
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
     * 开始模型训练
     * 当训练数据是从二进制文件获取的时候 用此方法
     * @param epochs 训练轮数
     * @param batchSize 分批大小
     * @return 返回训练过程中的loss和acc
     */
    public Map<String, float[]> start_trainModel_bin(int epochs, int batchSize){
        enableTrainModel = new EnableTrainModel(context, ENABLE_MODEL_FILE);
        String[] indexToLabel = getIndexToLabel(KEYWORD);
        Log.e("check", String.valueOf(indexToLabel.length));

        Map<String, float[][]> audioDataAndLabel = getAudioDataAndLabel(indexToLabel);

        float[][] audiosFeatures = audioDataAndLabel.get("audios_feature");
        float[][] audiosLabels = audioDataAndLabel.get("audios_labels");

        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                showResultView.setText("模型正在训练中，请等待。");
            }
        });

        // 模型训练
        Map<String, float[]> historyResult = enableTrainModel.train(audiosFeatures, audiosLabels, epochs, batchSize);

        // 保存权重
        File outputFile = new File(context.getExternalFilesDir("modelCKPT"),
                KEYWORD +"_"+ ENABLE_MODEL_FILE.split("[.]")[0]+ ".ckpt");

        enableTrainModel.save(outputFile);

        // 关闭模型
        enableTrainModel.close();
        enableTrainModel = null;

        // 将标签写入文件
        String labelOutputFile = new File(context.getExternalFilesDir("modelLabels"),
                KEYWORD +"_"+ ENABLE_MODEL_FILE.split("[.]")[0]+ ".bin").getAbsolutePath();
        CustomCommonUtils.writeStringArrayToFile(indexToLabel,labelOutputFile);

        // 训练完成
        isTraining = false;

        return historyResult;
    }

    /**
     * 递归删除文件夹
     * @param folder 文件夹路径
     */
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
     * @param selectFileList 选择后的文件列表
     */
    private boolean filterSelectFile(List<String> selectFileList){
        if (selectFileList==null){
            CustomCommonUtils.showCustomToast(context,"请选择唤醒文件!");
            return false;
        }
        if (selectFileList.size()<5){
            CustomCommonUtils.showCustomToast(context,"当前已选文件数量不足5个,请重新选择!");
            return false;
        }
        if (kw.size()!=1) {
            CustomCommonUtils.showCustomToast(context,"当前已选文件唤醒词不一致,请重新选择!");
            return false;
        }
        return true;
    }

    /**
     * 跳转页面选择文件后返回文件名
     * @param requestCode 请求码
     * @param resultCode 响应码
     * @param data 数据
     */
    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        kw = new ArrayList<>();
        if(requestCode==0 && resultCode==Activity.RESULT_OK){
            Bundle bundle = data.getExtras();
            selectFileList = bundle.getStringArrayList("data");
            if (selectFileList.size()!=0) {
                StringBuffer stringBuffer = new StringBuffer();
                for (String sf : selectFileList) {
                    stringBuffer.append(sf+"\n");
                    if (!kw.contains(sf.split("[_]")[0])) {
                        kw.add(sf.split("[_]")[0]);
                    }
                }

                StringBuffer keywords = new StringBuffer();
                for (String s : kw) {
                    keywords.append(s+";");
                }
                KEYWORD = selectFileList.get(0).split("[_]")[0];
                showFileSelectView.setText(stringBuffer);
                keywordView.setText(keywords);
            }
        }
    }

    /**
     * 获取 分类标签
     * @param customKeyword 输入自定义的关键词
     * @return 列表数据
     */
    private static String[] getIndexToLabel(String customKeyword){
        String[] indexToLabel = new String[3];
        indexToLabel[0] = NOISE;
        indexToLabel[1] = OTHER_KW;
        indexToLabel[2] = customKeyword;
        return indexToLabel;
    }

    /**
     * 递归查找目录下的wav文件和标签
     * @param file 文件路径
     * @param fileList 保存文件列表
     * @param labelList 保存的标签列表
     * @param label 当前标签
     */
    static void listFiles(File file,ArrayList<String> fileList,ArrayList<String> labelList,String label){
        if (file.isDirectory()){
            File[] files = file.listFiles();
            if (files!=null){
                for (File subFile : files) {
                    listFiles(subFile,fileList,labelList,label);
                }
            }
        }else {
            if(file.getName().endsWith(".wav")){
                fileList.add(file.getAbsolutePath());
                labelList.add(label);
            }
        }
    }


    /**
     * 处理数据,从文件中读取训练特征数据
     * 从选择的Wav文件输入到模型得出特征数据
     * 合并后打乱
     * @param indexToLabel 标签列表
     * @return map数据 {audios_feature:嵌入特征; audios_labels:目标标签}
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
            Interpreter augModel = new Interpreter(EmbeddingModel.loadModelFile(context, AUG_MODEL_FILE));

            // 导入提取特征模型
            EmbeddingModel embeddingModel = new EmbeddingModel(context, MODEL_FILE, feature_cnt);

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
                float[][] infer = embeddingModel.infer(output);

                // 加入到数组里面
                floatsDataArray.add(infer[0]);
                labelsArray.add(KEYWORD);

            }
            // 关闭模型
            augModel.close();
            embeddingModel.close();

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
     * 返回：Map 里面存的是文件路径和标签数据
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

        // 打乱数组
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

    @Override
    protected void onDestroy() {
        super.onDestroy();
        selectFileList=null;
    }
}