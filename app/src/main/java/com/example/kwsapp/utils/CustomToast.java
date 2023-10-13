package com.example.kwsapp.utils;

import android.content.Context;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import com.example.kwsapp.R;

public class CustomToast {
    public static void showToast(Context context, String message) {
        // 创建一个LayoutInflater对象
        LayoutInflater inflater = (LayoutInflater) context.getSystemService(Context.LAYOUT_INFLATER_SERVICE);

        // 加载布局文件
        View layout = inflater.inflate(R.layout.custom_toast, null);

        // 设置TextView显示的文本
        TextView text = (TextView) layout.findViewById(R.id.toast_text);
        text.setText(message);

        // 创建一个Toast对象
        Toast toast = new Toast(context);

        // 设置Toast的位置为屏幕中间
        toast.setGravity(Gravity.CENTER, 0, 0);

        // 设置Toast的显示时间
        toast.setDuration(Toast.LENGTH_SHORT);

        // 设置Toast的视图
        toast.setView(layout);

        // 显示Toast
        toast.show();
    }
}

