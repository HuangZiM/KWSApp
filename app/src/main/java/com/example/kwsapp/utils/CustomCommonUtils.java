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
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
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
    /**
     * 对话框
     */
    private static void showDialog(Context context) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("This is a dialog")
                .setMessage("This dialog will disappear in 2 seconds")
                .setPositiveButton("OK", null);
        AlertDialog dialog = builder.create();
        dialog.show();
        new Handler().postDelayed(new Runnable() {
            @Override
            public void run() {
                dialog.dismiss();
            }
        }, 2500);
    }

    /**
     * 加载模型文件
     */
    public static MappedByteBuffer loadModelFile(Context context, String filename) throws IOException {
        AssetFileDescriptor fileDescriptor = context.getAssets().openFd(filename);
        FileInputStream inputStream = new FileInputStream(fileDescriptor.getFileDescriptor());
        FileChannel fileChannel = inputStream.getChannel();
        long startOffset = fileDescriptor.getStartOffset();
        long declaredLength = fileDescriptor.getDeclaredLength();
        return fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength);
    }

    /**
     * 保存为pcm文件
     * @param audioBuffer
     */
    public static void toPcm(short[] audioBuffer, File pcmFile){
        FileOutputStream fos = null;
        DataOutputStream dos = null;
        if (pcmFile.exists()) pcmFile.delete();
        try {
            pcmFile.createNewFile();
            fos = new FileOutputStream(pcmFile);
            dos = new DataOutputStream(fos);
            for (short data : audioBuffer) {
                dos.writeShort(data);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }finally {
            if (dos!=null){
                try {
                    dos.close();
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }
            if (fos!=null){
                try {
                    fos.close();
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }
        }
    }


    public static ArrayList getFileName(File[] files) {
        ArrayList fileList = new ArrayList<String>();

        if (files != null) {// 先判断目录是否为空，否则会报空指针
            for (File file : files) {
                if (file.isDirectory()) {
                    getFileName(file.listFiles());
                } else {
                    String fileName = file.getName();
                    if (fileName.endsWith(".wav")) {
                        fileList.add(fileName);//将文件名添加到ListView
                    }
                }
            }
        }
        return fileList;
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

//    public static float[] readWav2Float(String filePath) {
//        File file = new File(filePath);
//        AudioInputStream audioInputStream = AudioSystem.getAudioInputStream(file);
//
//        byte[] audioBytes = new byte[audioInputStream.available()];
//        audioInputStream.read(audioBytes, 0, audioBytes.length);
//
//        float[] data = new float[audioBytes.length / 4];
//        ByteBuffer.wrap(audioBytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(data);
//
//        return data;
//    }

    public static float[] readWavFile(String wavFile) {
        File file = new File(wavFile);
        DataInputStream dis = null;
        // 读取音频数据
        byte[] header = new byte[44];
        byte[] data = new byte[(int) (file.length() - 44)];
        try {
            dis = new DataInputStream(new FileInputStream(file));
            // 读取wav文件头信息
            dis.read(header);

            // 解析wav文件头信息
            int channels = header[22]; // 通道数
            int sampleRate = (int) ((header[24] & 0xff) | (header[25] & 0xff) << 8 | (header[26] & 0xff) << 16 | (header[27] & 0xff) << 24); // 采样率
            int bitsPerSample = (int) ((header[34] & 0xff) | (header[35] & 0xff) << 8); // 采样位数
            Log.e("check","simplerate: "+sampleRate+"\nbitsPerSample: "+bitsPerSample+"\nchannels: "+channels);
            // 只支持16位采样位数和1通道
            if (bitsPerSample != 16 || channels != 1) {
                throw new IllegalArgumentException("Unsupported audio format");
            }

            dis.read(data);
            dis.close();
        } catch (FileNotFoundException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        // 解析音频数据为float数组
        float[] audioData = new float[40000];
        for (int i = 0; i < audioData.length; i++) {
            short sample = (short) ((data[i * 2] & 0xff) | (data[i * 2 + 1] & 0xff) << 8);
            audioData[i] = (float) sample / 32768.0f;
        }
        return audioData;
    }
}
