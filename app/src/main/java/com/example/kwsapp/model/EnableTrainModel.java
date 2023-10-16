package com.example.kwsapp.model;


import android.app.Activity;
import android.content.Context;
import android.util.Log;
import android.widget.TextView;

import com.example.kwsapp.R;
import com.example.kwsapp.utils.audioUtils.CustomAudioRecord;

import org.tensorflow.lite.Interpreter;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EnableTrainModel{

    private static Interpreter interpreter;
    private static String MODEL_FILE;
    private static Context context;
    static TextView showTrainResultView;
    private static String text="";
    private static Activity activity;
    private static int INPUT_CNT = 128;

    private static int OUT_CNT = 3;


    public EnableTrainModel(Context appContext, String modelFile){
        context = appContext;
        MODEL_FILE = modelFile;
        activity = (Activity)context;
        try {
            interpreter = new Interpreter(BaseModel.loadModelFile(context, modelFile));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
    public EnableTrainModel(Context appContext){
        context = appContext;
    }
    public EnableTrainModel(Interpreter mInterpreter){
        interpreter = mInterpreter;
    }
    public EnableTrainModel(){
    }
    public static EnableTrainModel create(Context context, String modelFile){
        return new EnableTrainModel(context,modelFile);
    }
    public Map<String, float[]> train(String[] inputFiles, float[] inputLabels, int epochsint, int batchSize){
        showTrainResultView = ((Activity)context).findViewById(R.id.show_train_result);
        // init parameter
        int NUM_EPOCHS = epochsint;
        int BATCH_SIZE = batchSize;
        int NUM_TRAININGS = inputLabels.length;
        int TOTAL_SIMPLE = 40000;
        int NUM_BATCHES = NUM_TRAININGS / BATCH_SIZE;
        Log.e("check", "total_num: "+NUM_TRAININGS);
        // 保存训练参数
        float[] losses = new float[NUM_EPOCHS];
        float[] acces = new float[NUM_EPOCHS];

        try (Interpreter interpreter = new Interpreter(BaseModel.loadModelFile(context, MODEL_FILE))){

            // To do audio read
            List<FloatBuffer> trainAudioBatches = new ArrayList<>(NUM_BATCHES+1);
            List<FloatBuffer> trainLabelBatches = new ArrayList<>(NUM_BATCHES+1);
            if (NUM_BATCHES>0){
                for (int i = 0; i < NUM_BATCHES; ++i) {
                    FloatBuffer trainAudios = ByteBuffer.allocateDirect(BATCH_SIZE * TOTAL_SIMPLE * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
                    FloatBuffer trainLabels = ByteBuffer.allocateDirect(BATCH_SIZE * 1 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();

                    // Fill the audio data values...
                    for (int j = i*BATCH_SIZE; j < i*BATCH_SIZE+BATCH_SIZE; j++) {
                        float[] floats = CustomAudioRecord.readWavFile(inputFiles[j]);
                        trainAudios.put(floats);
                        trainLabels.put(inputLabels[j]);
                    }
                    trainAudioBatches.add((FloatBuffer) trainAudios.rewind());
                    trainLabelBatches.add((FloatBuffer) trainLabels.rewind());

                }
            }
            int residueAudioNum = 0;

            // 剩余的继续加入
            if (NUM_BATCHES==0){
                residueAudioNum = NUM_TRAININGS;
            }else {
                residueAudioNum = NUM_TRAININGS - BATCH_SIZE * NUM_BATCHES;
            }
            FloatBuffer residueAudios = ByteBuffer.allocateDirect(residueAudioNum * TOTAL_SIMPLE * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
            FloatBuffer residueLabels = ByteBuffer.allocateDirect(residueAudioNum * 1 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
            if (residueAudioNum>0) {
                for (int i = NUM_BATCHES*BATCH_SIZE; i < NUM_BATCHES*BATCH_SIZE+residueAudioNum; i++) {
                    // 音频
                    float[] floats = CustomAudioRecord.readWavFile(inputFiles[i]);
                    inputFiles[i]=null;
                    residueAudios.put(floats);
                    // 标签
                    residueLabels.put(inputLabels[i]);
                }
            }
            trainAudioBatches.add((FloatBuffer) residueAudios.rewind());
            trainLabelBatches.add((FloatBuffer) residueLabels.rewind());

            inputFiles = null;
            inputLabels = null;

            // To do train model
            for (int epoch = 0; epoch < NUM_EPOCHS; ++epoch) {
                FloatBuffer loss = null;
                FloatBuffer acc = null;
                for (int batchIdx = 0; batchIdx < NUM_BATCHES+1; ++batchIdx) {
                    Map<String, Object> inputs = new HashMap<>();

                    // 获取批次
                    FloatBuffer audioBuffer = trainAudioBatches.get(batchIdx);
                    audioBuffer.rewind();

                    int total_length = audioBuffer.remaining();
                    float[] audioData = new float[total_length];
                    audioBuffer.get(audioData);
                    int audioCnt = total_length / TOTAL_SIMPLE;
                    float[][] audioData2D = new float[audioCnt][TOTAL_SIMPLE];
                    int index = 0;
                    for (int i = 0; i < audioCnt; i++) {
                        // 使用 System.arraycopy() 方法进行复制
                        System.arraycopy(audioData, index, audioData2D[i], 0, TOTAL_SIMPLE);
                        index += TOTAL_SIMPLE;
                    }

                    FloatBuffer labelBuffer = trainLabelBatches.get(batchIdx);
                    labelBuffer.rewind();
                    int labelBufferRemaining = labelBuffer.remaining();
                    float[] labelData = new float[labelBufferRemaining];
                    labelBuffer.get(labelData);

                    inputs.put("x", audioData2D);
                    inputs.put("y", labelData);

                    Map<String, Object> outputs = new HashMap<>();
                    loss = FloatBuffer.allocate(1);
                    acc = FloatBuffer.allocate(1);
                    outputs.put("loss", loss);
                    outputs.put("accuracy", acc);

                    interpreter.runSignature(inputs, outputs, "train");

                    if (batchIdx == NUM_BATCHES) {
                        losses[epoch] = loss.get(0);
                        acces[epoch] = acc.get(0);
                    };


                }
                if (((epoch + 1) % 10 == 0)||(epoch == NUM_EPOCHS)) {
                    text += "Finished " + (epoch + 1) + " epochs.\n - current loss: " + loss.get(0)
                            + "\n - current accuracy: "+acc.get(0)+"\n";
                    showTrainResultView.setText(text);
                    Log.e("score",
                            "Finished " + (epoch + 1) + " epochs, current loss: " + loss.get(0)
                                    + ", current accuracy: "+acc.get(0)
                    );
                }
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        Map<String, float[]> result = new HashMap<>();
        result.put("loss",losses);
        result.put("acc",acces);
        return result;
    }

    public Map<String, float[]> train(float[][] inputAudioFloat, float[][] inputLabels, int epochsint, int batchSize){
        showTrainResultView = ((Activity)context).findViewById(R.id.show_train_result);
        SimpleDateFormat dateFormat = new SimpleDateFormat("HH:mm:ss:SSS");
        // init parameter
        int NUM_EPOCHS = epochsint;
        int BATCH_SIZE = batchSize;
        int NUM_TRAININGS = inputLabels.length;
        int TOTAL_CNT = INPUT_CNT;
        int NUM_BATCHES = NUM_TRAININGS / BATCH_SIZE;
        Log.e("check", "total_num: " + NUM_TRAININGS);

        // 保存训练参数
        float[] losses = new float[NUM_EPOCHS];
        float[] acces = new float[NUM_EPOCHS];
        try (Interpreter interpreter = new Interpreter(BaseModel.loadModelFile(context, MODEL_FILE))){


            // To do audio read
            List<FloatBuffer> trainAudioBatches = new ArrayList<>(NUM_BATCHES+1);
            List<FloatBuffer> trainLabelBatches = new ArrayList<>(NUM_BATCHES+1);
            if (NUM_BATCHES>0){
                for (int i = 0; i < NUM_BATCHES; ++i) {
                    FloatBuffer trainAudios = ByteBuffer.allocateDirect(BATCH_SIZE * TOTAL_CNT * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
                    FloatBuffer trainLabels = ByteBuffer.allocateDirect(BATCH_SIZE * 1 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();

                    // Fill the audio data values...
                    for (int j = i*BATCH_SIZE; j < i*BATCH_SIZE+BATCH_SIZE; j++) {
//                        float[] floats = CustomAudioRecord.readWavFile(inputFiles[j]);
                        trainAudios.put(inputAudioFloat[j]);
                        trainLabels.put(inputLabels[j]);
                    }
                    trainAudioBatches.add((FloatBuffer) trainAudios.rewind());
                    trainLabelBatches.add((FloatBuffer) trainLabels.rewind());

                }
            }
            int residueAudioNum = 0;

            // 剩余的继续加入
            if (NUM_BATCHES==0){
                residueAudioNum = NUM_TRAININGS;
            }else {
                residueAudioNum = NUM_TRAININGS - BATCH_SIZE * NUM_BATCHES;
            }
            FloatBuffer residueAudios = ByteBuffer.allocateDirect(residueAudioNum * TOTAL_CNT * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
            FloatBuffer residueLabels = ByteBuffer.allocateDirect(residueAudioNum * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
            if (residueAudioNum>0) {
                for (int i = NUM_BATCHES*BATCH_SIZE; i < NUM_BATCHES*BATCH_SIZE+residueAudioNum; i++) {
                    // 音频
                    residueAudios.put(inputAudioFloat[i]);
                    // 标签
                    residueLabels.put(inputLabels[i]);
                }
            }
            trainAudioBatches.add((FloatBuffer) residueAudios.rewind());
            trainLabelBatches.add((FloatBuffer) residueLabels.rewind());

            inputAudioFloat = null;
            inputLabels = null;

            // To do train model
            for (int epoch = 0; epoch < NUM_EPOCHS; ++epoch) {
                FloatBuffer loss = null;
                FloatBuffer acc = null;
                for (int batchIdx = 0; batchIdx < NUM_BATCHES+1; ++batchIdx) {
                    Map<String, Object> inputs = new HashMap<>();

                    // 获取批次
                    FloatBuffer audioBuffer = trainAudioBatches.get(batchIdx);
                    audioBuffer.rewind();

                    int total_length = audioBuffer.remaining();
                    float[] audioData = new float[total_length];
                    audioBuffer.get(audioData);
                    int audioCnt = total_length / TOTAL_CNT;
                    float[][] audioData2D = new float[audioCnt][TOTAL_CNT];
                    int index = 0;
                    for (int i = 0; i < audioCnt; i++) {
                        // 使用 System.arraycopy() 方法进行复制
                        System.arraycopy(audioData, index, audioData2D[i], 0, TOTAL_CNT);
                        index += TOTAL_CNT;
                    }

                    FloatBuffer labelBuffer = trainLabelBatches.get(batchIdx);
                    labelBuffer.rewind();
                    int labelBufferRemaining = labelBuffer.remaining();
                    float[] labelData = new float[labelBufferRemaining];
                    labelBuffer.get(labelData);

                    inputs.put("x", audioData2D);
                    inputs.put("y", labelData);

                    Map<String, Object> outputs = new HashMap<>();
                    loss = FloatBuffer.allocate(1);
                    acc = FloatBuffer.allocate(1);
                    outputs.put("loss", loss);
                    outputs.put("accuracy", acc);

                    interpreter.runSignature(inputs, outputs, "train");

                    if (batchIdx == NUM_BATCHES) {
                        losses[epoch] = loss.get(0);
                        acces[epoch] = acc.get(0);
                    };

                }
                if (((epoch + 1) % 10 == 0)||(epoch == NUM_EPOCHS)) {
                    String time = dateFormat.format(new Date());
                    text += "Finished " + (epoch + 1) + " epochs.\tCurrentTime:"+time+"\n - current loss: " + loss.get(0)
                            + "\n - current accuracy: "+acc.get(0)+"\n";
                    showTrainResultView.setText(text);
                    Log.e("score",
                            "Finished " + (epoch + 1) + " epochs, current loss: " + loss.get(0)
                                    + ", current accuracy: "+acc.get(0)
                    );
                }
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        Map<String, float[]> result = new HashMap<>();
        result.put("loss",losses);
        result.put("acc",acces);
        return result;
    }

    /**
     * 保存模型
     */
    public void save(File outputFile){
        // To do save
        // Export the trained weights as a checkpoint file.
//        File outputFile = new File(context.getExternalFilesDir("modelCKPT"), MODEL_FILE.split("[.]")[0]+".ckpt");
        Map<String, Object> inputs = new HashMap<>();
        inputs.put("checkpoint_path", outputFile.getAbsolutePath());
        Map<String, Object> outputs = new HashMap<>();
        interpreter.runSignature(inputs, outputs, "save");
    }

    /**
     * 关闭模型
     */
    public void close(){
        if (interpreter!=null) {
            interpreter.close();
            interpreter=null;
        }
    }
//
//    @Override
//    public void run() {
//        activity.runOnUiThread(new Runnable() {
//            @Override
//            public void run() {
//                showTrainResultView.setText(text);
//            }
//        });
//    }

    /**
     * 安卓训练的模型，初始化并加载权重
     */
    public EnableTrainModel initModelAndWeights(Context context,String MODEL_FILE,File ckptFile){
        EnableTrainModel enableTrainModel = new EnableTrainModel(context, MODEL_FILE);
        enableTrainModel.loadWeights(ckptFile);
        return enableTrainModel;
//        try {
//            EnableTrainModel enableTrainModel = new EnableTrainModel(context, MODEL_FILE);
//            interpreter = new Interpreter(BaseModel.loadModelFile(context,MODEL_FILE));
//            File outputFile = new File(context.getExternalFilesDir("modelCKPT"), MODEL_FILE.split("[.]")[0]+".ckpt");
//            Map<String, Object> inputs = new HashMap<>();
//            inputs.put("checkpoint_path", outputFile.getAbsolutePath());
//            Map<String, Object> outputs = new HashMap<>();
//            interpreter.runSignature(inputs, outputs, "restore");
//        } catch (IOException e) {
//            e.printStackTrace();
//        }
    }

    //
    public void loadWeights(File ckptFile){
        Map<String, Object> inputs = new HashMap<>();
        inputs.put("checkpoint_path",  ckptFile.getAbsolutePath());
        Map<String, Object> outputs = new HashMap<>();
        interpreter.runSignature(inputs, outputs, "restore");
    }

    public void loadWeights(String ckptFilePath){
        Map<String, Object> inputs = new HashMap<>();
        inputs.put("checkpoint_path",  ckptFilePath);
        Map<String, Object> outputs = new HashMap<>();
        interpreter.runSignature(inputs, outputs, "restore");
    }

    /**
     * 初始化的权重模型后的预测，官网的例子
     */
    private void infer(Interpreter tflite){
            // Restore the weights from the checkpoint file.

        int NUM_TESTS = 10;
        FloatBuffer testImages = ByteBuffer.allocateDirect(NUM_TESTS * 28 * 28*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        FloatBuffer output = ByteBuffer.allocateDirect(NUM_TESTS * 10*4).order(ByteOrder.nativeOrder()).asFloatBuffer();

        // Fill the test data.

        // Run the inference.
        Map<String, Object> inputs = new HashMap<>();
        inputs.put("x", testImages.rewind());
        Map<String, Object> outputs = new HashMap<>();
        outputs.put("output", output);
        interpreter.runSignature(inputs, outputs, "infer");
        output.rewind();

        // Process the result to get the final category values.
        int[] testLabels = new int[NUM_TESTS];
        for (int i = 0; i < NUM_TESTS; ++i) {
            int index = 0;
            for (int j = 1; j < 10; ++j) {
                if (output.get(i * 10 + index) < output.get(i * 10 + j)) {
                    index = testLabels[j];
                }
            }
            testLabels[i] = index;
        }
    }


    public float[] infer(float[][] inputFloatsData){
        FloatBuffer preAudios = ByteBuffer.allocateDirect(INPUT_CNT*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        FloatBuffer preOutputs = ByteBuffer.allocateDirect(OUT_CNT*4).order(ByteOrder.nativeOrder()).asFloatBuffer();

        // Fill the test data.
        preAudios.put(inputFloatsData[0]);

        // Run the inference.
        Map<String, Object> inputs = new HashMap<>();
        inputs.put("x", preAudios.rewind());
        Map<String, Object> outputs = new HashMap<>();
        outputs.put("output", preOutputs);
        interpreter.runSignature(inputs, outputs, "infer");
        preOutputs.rewind();

        int remaining = preOutputs.remaining();
        float[] resultScore = new float[remaining];
        preOutputs.get(resultScore);
        return resultScore;

    }
}
