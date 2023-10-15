package com.example.kwsapp.utils;

import android.util.Log;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class CustomLabelCode {
    private static String[] indexToLabel;
    private static Map<String, Float> labelToIndex;
    private static int classNum;
    public CustomLabelCode(String[] indexToLabel){
        init(indexToLabel);
    }

    public CustomLabelCode() {

    }

    public static CustomLabelCode fit(String[] indexToLabel){
        return new CustomLabelCode(indexToLabel);
    }
    public void init(String[] mIndexToLabel){
        indexToLabel = mIndexToLabel;
        classNum = indexToLabel.length;
        labelToIndex = _labelToIndex();
    }


    public static Map<String, Float> _labelToIndex(){
        if (indexToLabel==null){
            throw new RuntimeException("indexTolabel is null");
        }
        Map<String, Float> map = new HashMap<>();
        for (int i = 0; i < indexToLabel.length; i++) {
            map.put(indexToLabel[i], (float) i);
        }
        return map;
    }


    public ArrayList<Float> convertDigitCodeArr(ArrayList<String> labelArr){
        ArrayList digitCode = new ArrayList<Float>(labelArr.size());
        if (labelToIndex==null){
            labelToIndex = _labelToIndex();
        }
        for (String label : labelArr) {
            digitCode.add(labelToIndex.get(label));
        }
        return digitCode;
    }

    /**
     * 数字编码 1D
     */
    public float[] convertDigitCode(String[] labelArr){
        float[] digitCode = new float[labelArr.length];
        if (labelToIndex==null){
            labelToIndex = _labelToIndex();
        }
        for (int i = 0; i < labelArr.length; i++) {
            digitCode[i]= labelToIndex.get(labelArr[i]);
        }
        return digitCode;
    }

    /**
     * 数字编码 2D
     */
    public float[][] convertDigitCode2D(String[] labelArr){
        float[][] digitCode = new float[labelArr.length][1];
        if (labelToIndex==null){
            labelToIndex = _labelToIndex();
        }
        for (int i = 0; i < labelArr.length; i++) {
            digitCode[i][0] =labelToIndex.get(labelArr[i]);
        }
        return digitCode;
    }

    /**
     * 独热编码
     */
    public ArrayList<float[]> convertOneHot(ArrayList<String> labelArr){
        if (indexToLabel==null){
            throw new RuntimeException("indexTolabel is null");
        }
        ArrayList<float[]> oneHotLabels = new ArrayList<>(labelArr.size());
        for (String label : labelArr) {
            float[] oneHot = new float[classNum];
            float index = labelToIndex.get(label);
            oneHot[(int)index] = 1.0f;
            oneHotLabels.add(oneHot);
        }
        return oneHotLabels;
    }

}
