package com.example.kwsapp.model;

import android.app.Activity;
import android.content.Context;
import android.util.Log;
import android.view.View;
import android.widget.TextView;

import com.example.kwsapp.R;
import com.example.kwsapp.utils.CustomCommonUtils;

import org.tensorflow.lite.Interpreter;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EmbedingModel implements Runnable {

    private static Interpreter interpreter;
    private static String MODEL_FILE;
    private static Context context;
    static TextView showTrainResultView;
    private static String text="";
    private static Activity activity;
    public EmbedingModel(Context context,String modelFile){
        this.context = context;
        this.MODEL_FILE = modelFile;
        this.activity = (Activity)context;
        try {
            interpreter = new Interpreter(CustomCommonUtils.loadModelFile(context, modelFile));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
    public EmbedingModel(Context context){
        this.context = context;
    }
    public EmbedingModel(Interpreter interpreter){
        this.interpreter = interpreter;
    }

    public EmbedingModel(){
    }
    public static EmbedingModel create(Context context, String modelFile){
        return new EmbedingModel(context,modelFile);
    }
    public void train(String[] inputFiles,float[] inputLabels,int epochsint,int batchSize){
        showTrainResultView = ((Activity)context).findViewById(R.id.show_train_result);
        try (Interpreter interpreter = new Interpreter(CustomCommonUtils.loadModelFile(context, MODEL_FILE))){
            // init parameter
            int NUM_EPOCHS = epochsint;
            int BATCH_SIZE = batchSize;
            int NUM_TRAININGS = inputLabels.length;
            int TOTAL_SIMPLE = 40000;
            int NUM_BATCHES = NUM_TRAININGS / BATCH_SIZE;
            Log.e("check", "total_num: "+NUM_TRAININGS);

            // To do audio read
            List<FloatBuffer> trainAudioBatches = new ArrayList<>(NUM_BATCHES+1);
            List<FloatBuffer> trainLabelBatches = new ArrayList<>(NUM_BATCHES+1);
            if (NUM_BATCHES>0){
                for (int i = 0; i < NUM_BATCHES; ++i) {
                    FloatBuffer trainAudios = ByteBuffer.allocateDirect(BATCH_SIZE * TOTAL_SIMPLE * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
                    FloatBuffer trainLabels = ByteBuffer.allocateDirect(BATCH_SIZE * 1 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();

                    // Fill the audio data values...
                    for (int j = i*BATCH_SIZE; j < i*BATCH_SIZE+BATCH_SIZE; j++) {
                        float[] floats = CustomCommonUtils.readWavFile(inputFiles[j]);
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
                    float[] floats = CustomCommonUtils.readWavFile(inputFiles[i]);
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
            float[] losses = new float[NUM_EPOCHS];
            float[] acces = new float[NUM_EPOCHS];
            for (int epoch = 0; epoch < NUM_EPOCHS; ++epoch) {
                FloatBuffer loss = null;
                FloatBuffer acc = null;
                for (int batchIdx = 0; batchIdx < NUM_BATCHES+1; ++batchIdx) {
                    Map<String, Object> inputs = new HashMap<>();

                    FloatBuffer audioBuffer = trainAudioBatches.get(batchIdx);
                    audioBuffer.rewind();
                    int audioBufferRemaining = audioBuffer.remaining();
                    float[] audioData = new float[audioBufferRemaining];
                    audioBuffer.get(audioData);
                    float[][] audioData2D = new float[NUM_TRAININGS][TOTAL_SIMPLE];
                    int index = 0;
                    for (int i = 0; i < NUM_TRAININGS; i++) {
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

                    if (batchIdx == NUM_BATCHES - 1) {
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
    }
    public void save(File outputFile){
        // To do save
        // Export the trained weights as a checkpoint file.
//        File outputFile = new File(context.getExternalFilesDir("modelCKPT"), MODEL_FILE.split("[.]")[0]+".ckpt");
        Map<String, Object> inputs = new HashMap<>();
        inputs.put("checkpoint_path", outputFile.getAbsolutePath());
        Map<String, Object> outputs = new HashMap<>();
        interpreter.runSignature(inputs, outputs, "save");
    }

    public void close(){
        if (interpreter!=null) {
            interpreter.close();
            interpreter=null;
        }
    }

    @Override
    public void run() {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                showTrainResultView.setText(text);
            }
        });
    }
}
