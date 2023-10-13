package com.example.kwsapp;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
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
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.kwsapp.model.MyClassifierModel;
import com.example.kwsapp.utils.CustomCommonUtils;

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

    //    private static final String MODEL_FILE = "yamnet_metadata.tflite";
    private static final String MODEL_FILE = "model.tflite";
    private static  final int class_num = 192; //521
    private static Button btnStartRecord;
    private static Button btnContinueRecord;
    private static Button btnModelTrain;
    private static AudioRecord audioRecord;
    private static TextView resultView;
    private boolean mIsRecording = false;
    private short[] audioBuffer;
    private float[] floatBuffer;
    private static Context context;
    private static Interpreter tflite;
    private static File pcmFile;
    float[][] outputData = new float[1][class_num];
    private static MyClassifierModel model;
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
        context = this;

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {

            ActivityCompat.requestPermissions(this, new String[] { Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE }, 1);
        }


        // 初始化录音缓冲区
        audioBuffer = new short[AUDIO_BUFFER_SIZE];
        // 初始化模型

//        tflite = initModel(context,MODEL_FILE);
        // 实例化模型
        try {
            model = MyClassifierModel.newInstance(context);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        resultView = findViewById(R.id.result_text_view);
        btnStartRecord = findViewById(R.id.startRecord);
        btnContinueRecord = findViewById(R.id.continueRecord);
        btnModelTrain = findViewById(R.id.modelTrain);

        btnModelTrain.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // 创建 Intent 对象，指定目标活动
                Intent intent = new Intent(MainActivity.this, TrainModelActivity.class);
                // 可选：传递数据到目标活动
//                intent.putExtra("key", value);
                // 启动目标活动
                startActivity(intent);
            }
        });

        // 初始化PCM文件，用于后面保存
        pcmFile = new File(getExternalFilesDir(Environment.DIRECTORY_MUSIC), "audioRecord.pcm");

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
            }
        });

        btnContinueRecord.setText("播放");
        btnContinueRecord.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                CustomCommonUtils.showCustomToast(context,"没有东西播放咯，嘿嘿嘿!!!");
//                String absolutePath = new File(getExternalFilesDir(Environment.DIRECTORY_MUSIC), "xiaowenxiaowen/xiaowenxiaowen_22_57_07.wav").getAbsolutePath();
//                try {
//                    playWav(absolutePath);
//                } catch (IOException e) {
//                    throw new RuntimeException(e);
//                }
            }
        });
    }




    @SuppressLint("MissingPermission")
    private void startRecording() {
        audioRecord = new AudioRecord(MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE_IN_HZ, IN_CHANNEL_CONFIG, AUDIO_FORMAT, AUDIO_BUFFER_SIZE*2);
        audioRecord.startRecording();
        mIsRecording = true;
        CustomCommonUtils.showToast(context,"正在录制中......");
        new Thread(new Runnable() {
            @Override
            public void run() {
//                录音
                float[][] inputData = recordAudio();

//                // 模型推理
//                float[] result_per = tfliteInfer(inputData, outputData)[0];
//                int maxIndex = CustomCommonUtils.findMaxIndex(result_per);

                String result = modelInference(model,inputData,context);
//                结果显示
                resultView.setText(result);
//                tflite.close();
            }
        }).start();

    }

    // 录制音频
    private float[][] recordAudio() {
        // 录制2.5秒音频
        floatBuffer = new float[AUDIO_BUFFER_SIZE];
        long startTime = System.currentTimeMillis();
        while (mIsRecording) {
            int numSamplesRead = audioRecord.read(audioBuffer, 0, audioBuffer.length);
//            if (numSamplesRead == AudioRecord.ERROR_INVALID_OPERATION ||
//                    numSamplesRead == AudioRecord.ERROR_BAD_VALUE) {
//                continue;
//            }
            for (int i = 0; i < numSamplesRead; i++) {
                floatBuffer[i] = (float) audioBuffer[i] / Short.MAX_VALUE;
            }
            long currentTime = System.currentTimeMillis();
            if (currentTime - startTime >= RECORD_DURATION_MS) {
                btnStartRecord.setText("开始录音");
                btnStartRecord.setBackgroundColor(Color.rgb(103,80,164));
                stopRecording();
                break;
            }
        }

        float[][] inputData = new float[1][floatBuffer.length];
        inputData[0]=floatBuffer;

        // 写pcm文件
        pcmFile = new File(getExternalFilesDir(Environment.DIRECTORY_MUSIC), "audioRecord.pcm");
        CustomCommonUtils.toPcm(audioBuffer,pcmFile);

        return inputData;
    }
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

    private void classifyRecord(){
        audioBuffer = new short[AUDIO_BUFFER_SIZE];
        int read = audioRecord.read(audioBuffer, 0, audioBuffer.length);
        Log.e("Check", String.valueOf(read));
        for (int i = 0; i < read; i++) {
            floatBuffer[i] = (float) audioBuffer[i] / Short.MAX_VALUE;
        }

        float[][] inputData = new float[1][floatBuffer.length];
        inputData[0]=floatBuffer;

        String result = modelInference(model,inputData,context);

//        结果显示
        resultView.setText(result);
//                tflite.close();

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


    public static float[][] tfliteInfer(float[][] inputData, float[][] outputData){
        tflite.run(inputData, outputData);
        return outputData;
    }

    /**
     * 模型预测 模型接口模式
     */
    public static String modelInference(MyClassifierModel model,float[][] inputData,Context context){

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


    // 播放Wav文件
    private void playWav(String filePath) throws IOException{
        MediaPlayer mediaPlayer = new MediaPlayer();
        mediaPlayer.setDataSource(filePath); //设置WAV文件的路径
        mediaPlayer.prepare();
        mediaPlayer.start();
    }

    // 播放PCM
    private void playPcm(int simpleRate) throws IOException{
        // 读 pcm 文件
        int length = (int)pcmFile.length()/2;
        if(!pcmFile.exists() || length==0) {
            CustomCommonUtils.showCustomToast(this,"音频文件不存在或为空");
            return;
        }
        short[] data = new short[length];
        FileInputStream fis = new FileInputStream(pcmFile);
        BufferedInputStream bis = new BufferedInputStream(fis);
        DataInputStream dis = new DataInputStream(bis);
        int i=0;
        while(dis.available()>0) {
            data[i] = dis.readShort();
            i++;
        }
        dis.close();
        bis.close();
        fis.close();

        AudioTrack audioTrack = new AudioTrack(AudioManager.STREAM_MUSIC, simpleRate, OUT_CHANNEL_CONFIG, AUDIO_FORMAT, length*2, AudioTrack.MODE_STREAM);
        audioTrack.play();
        audioTrack.write(data, 0, length);
        audioTrack.stop();
    }


    /**
     * 初始化模型，通用模式
     */
    private static Interpreter initModel(Context context,String MODEL_FILE){
        Interpreter tflite = null;
        try {
            tflite = new Interpreter(CustomCommonUtils.loadModelFile(context,MODEL_FILE));
        } catch (IOException e) {
            e.printStackTrace();
        }
        return tflite;
    }

    /**
     * 安卓训练的模型，初始化并加载权重
     */
    private Interpreter initModelAndWeights(Context context,String MODEL_FILE,File ckptFile){
        Interpreter tflite = null;
        try {
            tflite = new Interpreter(CustomCommonUtils.loadModelFile(context,MODEL_FILE));
            File outputFile = new File(context.getExternalFilesDir("modelCKPT"), MODEL_FILE.split("[.]")[0]+".ckpt");
            Map<String, Object> inputs = new HashMap<>();
            inputs.put("checkpoint_path", outputFile.getAbsolutePath());
            Map<String, Object> outputs = new HashMap<>();
            tflite.runSignature(inputs, outputs, "restore");
        } catch (IOException e) {
            e.printStackTrace();
        }
        return tflite;
    }

    /**
     * 初始化的权重模型后的预测
     */
    private void infer(Interpreter tflite){
        // Restore the weights from the checkpoint file.

        int NUM_TESTS = 1;
        int total_simple = AUDIO_BUFFER_SIZE;
        ByteBuffer testImages = ByteBuffer.allocateDirect(1*total_simple*4).order(ByteOrder.nativeOrder());
        ByteBuffer output = ByteBuffer.allocateDirect(1*3*4).order(ByteOrder.nativeOrder());

        // Fill the test data.

        // Run the inference.
        Map<String, Object> inputs = new HashMap<>();
        inputs.put("x", testImages.rewind());
        Map<String, Object> outputs = new HashMap<>();
        outputs.put("output", output);
        tflite.runSignature(inputs, outputs, "infer");
        output.rewind();

//      待改
        // Process the result to get the final category values.
//        int[] testLabels = new int[NUM_TESTS];
//        for (int i = 0; i < NUM_TESTS; ++i) {
//            int index = 0;
//            for (int j = 1; j < 10; ++j) {
//                if (output.get(i * 10 + index) < output.get(i * 10 + j)) index = testLabels[j];
//            }
//            testLabels[i] = index;
//        }
    }

//    private void recognizeAudio(String filePath) {
//        // load TensorFlow model and perform recognition
//        try {
//            tflite = new Interpreter(loadModelFile(this, MODEL_FILE));
//            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
//                byte[] audioData = Files.readAllBytes(Paths.get(filePath));
//                float[] audioFloatData = new float[audioData.length / 2];
//                ByteBuffer.wrap(audioData).order(ByteOrder.LITTLE_ENDIAN)
//                        .asShortBuffer().get(audioFloatData);
//                float[][] output = new float[1][192];
//                tflite.run(audioFloatData, output);
//            }
//        } catch (IOException e) {
//            throw new RuntimeException(e);
//        }
//
//    }
}