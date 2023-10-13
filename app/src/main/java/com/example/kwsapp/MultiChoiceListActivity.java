package com.example.kwsapp;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.util.Log;
import android.view.View;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.ListView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.kwsapp.Adapter.MultipleLvAdapter;

import java.util.ArrayList;
import java.util.List;

public class MultiChoiceListActivity extends AppCompatActivity {

    private ListView mlistview;
    private MultipleLvAdapter madapter;
    private String[] audioFileList;
    private Context context;
    private Button btnCommit;
    private Button btnCancel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.listview_flie);
        context=this;
//        getData();

        audioFileList = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC).list();

        mlistview = findViewById(R.id.lv);
        btnCommit = findViewById(R.id.commit);
        btnCancel = findViewById(R.id.cancel);

        madapter = new MultipleLvAdapter(audioFileList,context,mlistview);
        mlistview.setChoiceMode(AbsListView.CHOICE_MODE_MULTIPLE);
        mlistview.setAdapter(madapter);
        mlistview.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
//                CustomCommonUtils.showToast(context,"item " + position);
                madapter.notifyDataSetChanged();
            }
        });

        btnCommit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ArrayList<String> dataList = new ArrayList<>();
                long[] checkedItemIds = mlistview.getCheckedItemIds();
                for (long checkedItemId : checkedItemIds) {
                    String s = audioFileList[(int) checkedItemId];
                    dataList.add(s);
                }
                Intent resultIntent = new Intent();
                Bundle bundle = new Bundle();
                bundle.putStringArrayList("data",dataList);
                resultIntent.putExtras(bundle);
                setResult(Activity.RESULT_OK,resultIntent);
                finish();
            }
        });
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

    }

    void getData(){
        for (int i = 1; i <= 15; i++) {
            audioFileList[i] = i+".pcm";
        }
    }
}
