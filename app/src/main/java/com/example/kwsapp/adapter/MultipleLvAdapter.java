package com.example.kwsapp.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import com.example.kwsapp.R;
import com.example.kwsapp.bean.FilePathName;

import java.util.ArrayList;
import java.util.Collections;

public class MultipleLvAdapter extends BaseAdapter {

    private ArrayList<FilePathName> audioPathArr;
    private Context context;
    private ListView listView;

    public MultipleLvAdapter(Context appContext,ArrayList<FilePathName> listPath,ListView lv) {

        Collections.sort(listPath);
        audioPathArr = listPath;
        context = appContext;
        listView = lv;
    }
    public ArrayList<FilePathName> getListPath() {
        return audioPathArr;
    }

    public void setListPath(ArrayList<FilePathName> listPath) {
        this.audioPathArr = listPath;
    }

    @Override
    public int getCount() {
        return audioPathArr.size();
    }

    @Override
    public Object getItem(int position) {
        return audioPathArr.get(position);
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
            convertView = LayoutInflater.from(context).inflate(R.layout.listview_item,null);
            viewHolder.tv_context = convertView.findViewById(R.id.tv_content);
            viewHolder.iv_ischeck = convertView.findViewById(R.id.iv_ischeck);
            convertView.setTag(viewHolder);
        }else {
            viewHolder = (ViewHolder) convertView.getTag();
        }
        // 设置显示文本内容
        viewHolder.tv_context.setText(audioPathArr.get(position).getFileName());
        // 监听选中的位置
        if (listView.isItemChecked(position)){
            viewHolder.iv_ischeck.setImageResource(R.drawable.alert_dark_frame);

        }else {
            viewHolder.iv_ischeck.setImageResource(R.drawable.alert_light_frame);
        }
        return convertView;
    }

    private final class ViewHolder{
        private TextView tv_context;
        private ImageView iv_ischeck;

    }
}