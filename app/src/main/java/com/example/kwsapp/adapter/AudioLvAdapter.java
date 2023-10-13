package com.example.kwsapp.adapter;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import com.example.kwsapp.R;

import java.io.File;
import java.util.ArrayList;

public class AudioLvAdapter extends BaseAdapter {

    private ArrayList<String> audioPathList;
    private Context context;


    public AudioLvAdapter(Context context,ArrayList<String> listPath) {
        this.audioPathList = listPath;
        this.context = context;
    }
    public ArrayList<String> getListPath() {
        return audioPathList;
    }

    public void setListPath(ArrayList<String> listPath) {
        this.audioPathList = listPath;
    }


    @Override
    public int getCount() {
        return audioPathList.size();
    }

    @Override
    public Object getItem(int position) {
        return audioPathList.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public boolean hasStableIds() {//这个需要return true ！ getCheckedItemIds 才会有作用
        return true;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder viewHolder;
        if (convertView==null){
            viewHolder = new ViewHolder();
            convertView = LayoutInflater.from(context).inflate(R.layout.listview_item2,null);
            viewHolder.tvContext = convertView.findViewById(R.id.tv_audio);
            viewHolder.btnDelete = convertView.findViewById(R.id.btn_delete);
            convertView.setTag(viewHolder);
        }else {
            viewHolder = (ViewHolder) convertView.getTag();
        }
        viewHolder.tvContext.setText(audioPathList.get(position));
        viewHolder.btnDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(context)
                        .setTitle("确认删除")
                        .setMessage("确定删除该文件吗")
                        .setPositiveButton("确定", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                String fileName = audioPathList.get(position);
                                audioPathList.remove(position);
                                File wavDir = new File(context.getExternalFilesDir("audioFile"),"wavFile");
                                File wavFile = new File(wavDir, fileName);
                                wavFile.delete();
                                notifyDataSetChanged();
                            }
                        })
                        .setNegativeButton("取消",null)
                        .show();
            }
        });
        return convertView;
    }

    private final class ViewHolder{
        private TextView tvContext;
        private Button btnDelete;

    }
}