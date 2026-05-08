package com.example.pitch.pojo;

public class Workflow {
    private int id;
    private String name;
    private String apiKey;
    private long createdTime;

    // 构造方法
    public Workflow() {}

    public Workflow(String name, String apiKey) {
        this.name = name;
        this.apiKey = apiKey;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setId(int id) {
        this.id = id;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public void setCreatedTime(long createdTime) {
        this.createdTime = createdTime;
    }

    public long getCreatedTime() {
        return createdTime;
    }

    public String getApiKey() {
        return apiKey;
    }
}