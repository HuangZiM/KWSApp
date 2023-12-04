package com.example.kwsapp.model;

import android.content.Context;
import android.content.res.AssetFileDescriptor;


import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.Tensor;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;

public class EmbeddingModel {

    private String MODEL_FILE;
    private Context context;
    private Interpreter tflite;
    private int class_num=128;

    public String getModelFile() {
        return MODEL_FILE;
    }

    public Interpreter getTflite() {
        return tflite;
    }

    public EmbeddingModel(Context appContext, String model, int classNum){
        context = appContext;
        MODEL_FILE = model;
        class_num = classNum;
        tflite = initModel(context,model);
    }
    public EmbeddingModel(Context appContext, String model){
        context = appContext;
        MODEL_FILE = model;
        tflite = initModel(context,model);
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

        Interpreter.Options options = new Interpreter.Options().setNumThreads(2);
        try {
            tflite = new Interpreter(loadModelFile(context,model),options);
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

    public void close(){
        if (tflite!=null){
            tflite.close();
        }
    }

    public Tensor getInputTensor(){
        Tensor inputTensor = tflite.getInputTensor(0);
        return inputTensor;
    }
    public Tensor getOutputTensor(){
        Tensor outputTensor = tflite.getOutputTensor(0);
        return outputTensor;
    }
}

//    /**
//     * 官网的方法，自己的音频模型用不了
//     */
//    public String registerAudioClassifierInference(Context context,float[] inputData) throws IOException {
//
////        TensorBuffer inputBuffer = TensorBuffer.createFixedSize(new int[]{1, inputData.length}, DataType.FLOAT32);
////        inputBuffer.loadArray(inputData);
//
//        AudioClassifier audioClassifier = AudioClassifier.createFromFile(context, MODEL_FILE);
//        TensorAudio inputTensorAudio = audioClassifier.createInputTensorAudio();
//        inputTensorAudio.load(inputData);
//        List<Classifications> output = audioClassifier.classify(inputTensorAudio);
//        Classifications classifications = output.get(0);
//        List<Category> categories = classifications.getCategories();
//        Category category = categories.get(0);
//        String label = category.getLabel();
//        float score = category.getScore();
//        return label+" : "+score;
//    }
