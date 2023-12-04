package com.example.kwsapp.model;

import android.content.Context;
import android.util.Log;

import java.io.File;

public class CombinationModel {
    /**
     * 组合 初始化嵌入模型和初始化可训练模型 进行预测
     */
    private Context context;
    private EmbeddingModel embeddingModel;
    private EnableTrainModel enableTrainModel;
//    private int CLASS_NUM = 3;

    public CombinationModel(Context appContext, String baseModelName, String enableTrainModelName, File ckptFile){
        if (!ckptFile.exists()) {
            throw new IllegalArgumentException("文件不存在");
        }
        context = appContext;
        // 初始化基础模型模型
        embeddingModel = new EmbeddingModel(context, baseModelName);
        // 创建已经训练的模型
        enableTrainModel = new EnableTrainModel(context, enableTrainModelName);
        // 装载权重
        enableTrainModel.loadWeights(ckptFile);
    }


    public CombinationModel(Context appContext, String baseModelName, String enableTrainModelName, String ckptFilePath){
        context = appContext;
        // 初始化基础模型模型
        embeddingModel = new EmbeddingModel(context, baseModelName);
        // 创建已经训练的模型
        enableTrainModel = EnableTrainModel.create(context, enableTrainModelName);
        // 装载权重
        enableTrainModel.loadWeights(ckptFilePath);
        Log.e("check","模型已经加载完成");
    }

    public float[] infer(float[][] inputWavFloats){
        float[][] outputFeature = embeddingModel.infer(inputWavFloats);
        float[] inferResult = enableTrainModel.infer(outputFeature);
        return inferResult;
    }

    public void close(){
        if (embeddingModel !=null){
            embeddingModel.close();
        }
        if (enableTrainModel!=null){
            enableTrainModel.close();
        }
    }
}
