package com.example.kwsapp.model;

import android.content.Context;
import android.content.res.AssetFileDescriptor;

import com.example.kwsapp.utils.CustomCommonUtils;

import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.support.audio.TensorAudio;
import org.tensorflow.lite.support.label.Category;
import org.tensorflow.lite.task.audio.classifier.AudioClassifier;
import org.tensorflow.lite.task.audio.classifier.Classifications;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.List;

public class BaseModel {

    private static String MODEL_FILE;
    private static Context context;
    private static Interpreter tflite;
    private static int class_num=128;

    public static String getModelFile() {
        return MODEL_FILE;
    }

    public static Interpreter getTflite() {
        return tflite;
    }

    public BaseModel(Context appContext, String model,int class_num){
        this.context = appContext;
        this.MODEL_FILE = model;
        this.class_num = class_num;
        this.tflite = initModel(context,model);
    }
    public BaseModel(Context appContext, String model){
        this.context = appContext;
        this.MODEL_FILE = model;
        this.tflite = initModel(context,model);
    }

    /**
     * 加载模型文件
     */
    public static MappedByteBuffer loadModelFile(Context context, String filename) throws IOException {
        AssetFileDescriptor fileDescriptor = context.getAssets().openFd(filename);
        FileInputStream inputStream = new FileInputStream(fileDescriptor.getFileDescriptor());
        FileChannel fileChannel = inputStream.getChannel();
        long startOffset = fileDescriptor.getStartOffset();
        long declaredLength = fileDescriptor.getDeclaredLength();
        return fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength);
    }

    /**
     * 初始化模型，通用模式
     */
    private static Interpreter initModel(Context context, String model){
        Interpreter tflite = null;
        try {
            tflite = new Interpreter(loadModelFile(context,model));
        } catch (IOException e) {
            e.printStackTrace();
        }
        return tflite;
    }

    /**
     * 通用模式,输出
     */
    public float[][] infer(float[][] inputData){
        float[][] outputData = new float[inputData.length][class_num];
        tflite.run(inputData, outputData);
        return outputData;
    }


    /**
     * 官网的方法，自己的音频模型用不了
     */
    public static String registerAudioClassifierInference(Context context,float[] inputData) throws IOException {

//        TensorBuffer inputBuffer = TensorBuffer.createFixedSize(new int[]{1, inputData.length}, DataType.FLOAT32);
//        inputBuffer.loadArray(inputData);

        AudioClassifier audioClassifier = AudioClassifier.createFromFile(context, MODEL_FILE);
        TensorAudio inputTensorAudio = audioClassifier.createInputTensorAudio();
        inputTensorAudio.load(inputData);
        List<Classifications> output = audioClassifier.classify(inputTensorAudio);
        Classifications classifications = output.get(0);
        List<Category> categories = classifications.getCategories();
        Category category = categories.get(0);
        String label = category.getLabel();
        float score = category.getScore();
        return label+" : "+score;
    }
}
