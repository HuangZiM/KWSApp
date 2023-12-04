package com.example.kwsapp;

import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.kwsapp.adapter.AudioLvAdapter;
import com.example.kwsapp.bean.FilePathName;
import com.example.kwsapp.utils.CustomCommonUtils;
import com.example.kwsapp.utils.audioUtils.CustomAudioRecord;
import com.example.kwsapp.widget.AntiAudioWaveSurfaceView;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;

public class AudioCollectActivity extends AppCompatActivity {

    private ListView fileListview;
    private Context context;
    private Button btnStartRecord;
    private EditText keywordEdit;
    private EditText nameEdit;
    private EditText genderEdit;
    private EditText ageEdit;
    private TextView showException;
    private CustomAudioRecord customAudioRecord;
    private AudioLvAdapter mAdapter;
    private File wavDir;
    private String keyword;
    private String name;
    private String gender;
    private String age;
    private ArrayList<FilePathName> audioFileArr;
    float durationSeconds = 2.5f;
    private AntiAudioWaveSurfaceView antiAudioWaveView;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_audio_collect);
        context = this;
        wavDir = new File(getExternalFilesDir("audioFile"), "wavFile");
        if (!wavDir.exists()){
            wavDir.mkdir();
        }
        btnStartRecord = findViewById(R.id.record_audio);
        nameEdit = findViewById(R.id.name);
        genderEdit = findViewById(R.id.gender);
        ageEdit = findViewById(R.id.age);
        keywordEdit = findViewById(R.id.keyword);
        showException = findViewById(R.id.show_exception);
        fileListview = findViewById(R.id.audio_lv);
        antiAudioWaveView = findViewById(R.id.antiAudioWaveView);

        audioFileArr = new ArrayList<>();
        String[] list = wavDir.list();
        for (String file : list) {
            audioFileArr.add(new FilePathName(file));
        }
        mAdapter = new AudioLvAdapter(context, audioFileArr);
        fileListview.setAdapter(mAdapter);

        btnStartRecord.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                keyword = String.valueOf(keywordEdit.getText());
                name = String.valueOf(nameEdit.getText());
                age = String.valueOf(ageEdit.getText());
                gender = String.valueOf(genderEdit.getText());
                if (checkEdit()) {
                    customAudioRecord = new CustomAudioRecord(context, antiAudioWaveView);

                    SimpleDateFormat format = new SimpleDateFormat("yyMMddHHmmss");
                    String time = format.format(new Date());

                    FilePathName filePathName = new FilePathName(keyword, Long.valueOf(time), name, gender, age,".wav");

                    String outWavFile = new File(wavDir, filePathName.getFileName()).getAbsolutePath();

                    if (customAudioRecord.isRecording()){
                        CustomCommonUtils.showCustomToast(context,"正在录制中，请稍后!");
                    }else {
                        customAudioRecord.setRecording(true);
                        btnStartRecord.setText("停止录制");
                        btnStartRecord.setBackgroundColor(Color.rgb(255,10,10));
                        new Thread(new Runnable() {
                            @Override
                            public void run() {
                                try {
                                    customAudioRecord.audioRecord(durationSeconds, outWavFile);
                                } catch (IOException e) {
                                    throw new RuntimeException(e);
                                }finally {
                                }
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        btnStartRecord.setText("录制音频");
                                        btnStartRecord.setBackgroundColor(Color.rgb(103,80,164));
                                        audioFileArr.add(filePathName);
                                        Collections.sort(audioFileArr);
                                        mAdapter.notifyDataSetChanged();
                                    }
                                });
                            }
                        }).start();
                    }
                }
            }
        });
    }

    /**
     * 检查 editView 的输入情况
     */
    public Boolean checkEdit(){
        if (keyword.equals("")||keyword==null){
            showException.setText("请输入唤醒词!");
            return false;
        }if (name.equals("")||name==null){
            showException.setText("请输入录音人!");
            return false;
        }if (keyword.equals("")||keyword==null){
            showException.setText("请输入年龄!");
            return false;
        }if (keyword.equals("")||keyword==null){
            showException.setText("请输入性别!");
            return false;
        }
        showException.setText("");
        return true;
    }

    @Override
    protected void onResume() {
        super.onResume();
    }

}
