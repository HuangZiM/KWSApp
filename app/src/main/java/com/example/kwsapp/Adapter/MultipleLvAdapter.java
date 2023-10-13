package com.example.kwsapp.Adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import com.example.kwsapp.R;

import java.util.List;

public class MultipleLvAdapter extends BaseAdapter {

    private String[] audioPathList;
    private Context context;
    private ListView listView;

    public MultipleLvAdapter(String[] listPath, Context context,ListView lv) {
        this.audioPathList = listPath;
        this.context = context;
        this.listView = lv;
    }
    public String[] getListPath() {
        return audioPathList;
    }

    public void setListPath(String[] listPath) {
        this.audioPathList = listPath;
    }



    @Override
    public int getCount() {
        return audioPathList.length;
    }

    @Override
    public Object getItem(int position) {
        return audioPathList[position];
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

//        TextView tv = convertView.findViewById(R.id.tv_content);
        viewHolder.tv_context.setText(audioPathList[position]);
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