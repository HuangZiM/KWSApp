package com.example.kwsapp.utils;

import static android.content.Context.WINDOW_SERVICE;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Point;
import android.os.Build;
import android.os.Handler;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import com.example.kwsapp.R;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.Random;
import java.util.stream.IntStream;
public class CustomCommonUtils {
    /**
     * 浮窗 只能在底部显示
     */
    public static void showToast(Context context, String text) {
        Toast toast = Toast.makeText(context, text, Toast.LENGTH_SHORT);
        WindowManager windowManager = (WindowManager) context.getSystemService(WINDOW_SERVICE);
        Point size = new Point();
        windowManager.getDefaultDisplay().getSize(size);
        toast.setGravity(Gravity.CENTER, 0, 0);
        toast.show();
    }
    /**
     * 自定义浮窗
     */
    public static void showCustomToast(Context context, String text) {
        LayoutInflater layoutInflater = LayoutInflater.from(context);
        View inflate = layoutInflater.inflate(R.layout.custom_toast, null);
        TextView tx = inflate.findViewById(R.id.toast_text);
        tx.setText(text);
        Toast toast = new Toast(context);
        toast.setDuration(Toast.LENGTH_SHORT);
        toast.setView(inflate);
        toast.setGravity(Gravity.CENTER, 0, 0);
        toast.show();
    }


    public static int findMaxIndex(float[] arr) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            return IntStream.range(0, arr.length)
                    .reduce((i, j) -> arr[i] > arr[j] ? i : j)
                    .getAsInt();
        }else {
            return findMaxIndex_jdk1_8(arr);
        }

    }
    public static int findMaxIndex_jdk1_8(float[] arr) {
        int maxIndex = 0;
        for (int i = 1; i < arr.length; i++) {
            if (arr[i] > arr[maxIndex]) {
                maxIndex = i;
            }
        }
        return maxIndex;
    }

    public static void writeStringArrayToFile(String[] array, String filePath) {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(filePath))) {
            oos.writeObject(array);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    public static String[] readStringArrayFromFile(String filePath) {
        try(ObjectInputStream ois = new ObjectInputStream(new FileInputStream(filePath))){
            Object object = ois.readObject();
            if (object instanceof String[]) {
                return (String[]) object;
            }
        } catch (FileNotFoundException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (ClassNotFoundException e) {
            throw new RuntimeException(e);
        }
        return null;
    }
}
