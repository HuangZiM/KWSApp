package com.example.kwsapp.bean;

import androidx.annotation.NonNull;

import java.io.Serializable;

public class FilePathName implements Serializable,Comparable<FilePathName> {

    private String suffix;
    private String keyword;
    private Long timeStamp;
    private String name;
    private String gender;
    private String age;

    public FilePathName(String keyword, Long timeStamp, String name, String gender, String age,String suffix) {
        this.keyword = keyword;
        this.timeStamp = timeStamp;
        this.name = name;
        this.gender = gender;
        this.age = age;
        this.suffix = suffix;
    }
    public FilePathName(String fileName) {
        String[] tmp = fileName.split("[.]");
        String[] baseName = tmp[0].split("[_]");
        this.keyword = baseName[0];
        this.timeStamp = Long.valueOf(baseName[1]);
        this.name = baseName[2];
        this.gender = baseName[3];
        this.age = baseName[4];
        this.suffix = "."+tmp[1];
    }
    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public Long getTimeStamp() {
        return timeStamp;
    }

    public void setTimeStamp(Long timeStamp) {
        this.timeStamp = timeStamp;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public String getAge() {
        return age;
    }

    public void setAge(String age) {
        this.age = age;
    }

    public String getSuffix() {
        return suffix;
    }

    public void setSuffix(String suffix) {
        this.suffix = suffix;
    }

    @NonNull
    @Override
    public String toString() {
        return  this.keyword+ "_" + this.timeStamp + "_" + this.name + "_" + this.gender + "_" + this.age + this.suffix;
    }
    public String getFileName() {
        return  this.keyword+ "_" + this.timeStamp + "_" + this.name + "_" + this.gender + "_" + this.age + this.suffix;
    }
    @Override
    public int compareTo(FilePathName o) {
        int result = o.getKeyword().compareTo(this.keyword);
        if (result == 0) {
            result = o.getTimeStamp().compareTo(this.timeStamp);
        }
        return result;
    }
}
