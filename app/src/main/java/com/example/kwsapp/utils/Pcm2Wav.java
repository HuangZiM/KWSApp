package com.example.kwsapp.utils;

import android.util.Log;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;

public class Pcm2Wav {

    /*
    * 头部信息
    */
    private byte[] createWavHeader(int dataSize, int sampleRate, int channels, int format) {
        byte[] header = new byte[44];
        int byteRate = sampleRate * channels * format / 8;

        header[0] = 'R'; // RIFF chunk descriptor
        header[1] = 'I';
        header[2] = 'F';
        header[3] = 'F';
        writeInt(header, 4, dataSize + 36); // file size - 8 bytes

        header[8] = 'W'; // file type
        header[9] = 'A';
        header[10] = 'V';
        header[11] = 'E';

        header[12] = 'f'; // format chunk descriptor
        header[13] = 'm';
        header[14] = 't';
        header[15] = ' ';
        writeInt(header, 16, 16); // format chunk size
        writeShort(header, 20, (short) 1); // audio format (1 = PCM)
        writeShort(header, 22, (short) channels); // number of channels
        writeInt(header, 24, sampleRate); // sample rate
        writeInt(header, 28, byteRate); // byte rate
        writeShort(header, 32, (short) (channels * format / 8)); // block align
        writeShort(header, 34, (short) format); // bits per sample

        header[36] = 'd'; // data chunk descriptor
        header[37] = 'a';
        header[38] = 't';
        header[39] = 'a';
        writeInt(header, 40, dataSize); // data chunk size

        return header;
    }
    private void writeInt(byte[] buffer, int offset, int value) {
        buffer[offset] = (byte) (value & 0xFF);
        buffer[offset + 1] = (byte) ((value >> 8) & 0xFF);
        buffer[offset + 2] = (byte) ((value >> 16) & 0xFF);
        buffer[offset + 3] = (byte) ((value >> 24) & 0xFF);
    }
    private void writeShort(byte[] buffer, int offset, short value) {
        buffer[offset] = (byte) (value & 0xFF);
        buffer[offset + 1] = (byte) ((value >> 8) & 0xFF);
    }

    /**
     * pcm文件大小端处理
     */
    public static String bigtolittle(String fileName) throws IOException {

        File pcmFile = new File(fileName);    //filename为pcm文件，请自行设置

        InputStream in = null;
        byte[] bytes = null;
        in = new FileInputStream(pcmFile);
        bytes = new byte[in.available()]; //in.available()是得到文件的字节数
        int length = bytes.length;
        while (length != 1){
            long i =  in.read(bytes,0,bytes.length);
            if(i == -1){
                break;
            }
            length-=i;
        }

        int dataLength = bytes.length;
        int shortlength = dataLength / 2;
        ByteBuffer byteBuffer = ByteBuffer.wrap(bytes, 0, dataLength);
        ShortBuffer shortBuffer = byteBuffer.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();//此处设置大小端
        short[] shorts = new short[shortlength];
        shortBuffer.get(shorts, 0, shortlength);
        File tempFile = File.createTempFile("pcm",null);//输出为临时文件
        String pcmtem = tempFile.getPath();
        FileOutputStream fos = new FileOutputStream(tempFile);
        BufferedOutputStream bos = new BufferedOutputStream(fos);
        DataOutputStream dos = new DataOutputStream(bos);

        for (int i = 0; i < shorts.length; i++) {
            dos.writeShort(shorts[i]);
        }

        dos.close();
        bos.close();
        fos.close();
        in.close();
        Log.d("gg", "bigtolittle: "+"="+shorts.length);

        return pcmtem;
    }
}
