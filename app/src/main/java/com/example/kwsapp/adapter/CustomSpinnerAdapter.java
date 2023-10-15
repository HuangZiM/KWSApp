package com.example.kwsapp.adapter;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.TextView;

import com.example.kwsapp.R;

import java.io.File;
import java.util.List;

public class CustomSpinnerAdapter extends BaseAdapter {
    private Context context;
    private List<String> data;

    public CustomSpinnerAdapter(Context context, List<String> data) {
        this.context = context;
        this.data = data;
    }

    @Override
    public int getCount() {
        return data.size();
    }

    @Override
    public Object getItem(int position) {
        return data.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder viewHolder;
        if (convertView==null){
            viewHolder = new ViewHolder();
            convertView = LayoutInflater.from(context).inflate(R.layout.custom_spinner_item,null);
            viewHolder.tvContext = convertView.findViewById(R.id.tv_model);
            viewHolder.btnDelete = convertView.findViewById(R.id.btn_delete);
            viewHolder.btnDelete.setClickable(true);
            convertView.setTag(viewHolder);
        }else {
            viewHolder = (ViewHolder) convertView.getTag();
        }

        viewHolder.tvContext.setText(data.get(position));
        // 添加长按事件监听器
        viewHolder.btnDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(context)
                        .setTitle("确认删除")
                        .setMessage("确定删除该文件吗")
                        .setPositiveButton("确定", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                String fileName = data.get(position);
                                data.remove(position);
                                File modelCKPTFile = new File(context.getExternalFilesDir("modelCKPT"),fileName);
                                File labelsFile = new File(context.getExternalFilesDir("modelLabels"), fileName.split("[.]")[0] + ".bin");
                                modelCKPTFile.delete();
                                labelsFile.delete();
                                notifyDataSetChanged();
                            }
                        })
                        .setNegativeButton("取消",null)
                        .show();
                notifyDataSetChanged();
            }
        });
        return convertView;
    }

    private final class ViewHolder{
        private TextView tvContext;
        private TextView btnDelete;

    }
}

