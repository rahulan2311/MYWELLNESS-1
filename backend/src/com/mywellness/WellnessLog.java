package com.mywellness;

import java.sql.Date;

public class WellnessLog {
    private int logId;
    private int userId;
    private Date logDate;
    private int mood;
    private Integer stressLevel;
    private String activity;
    private Integer activityDuration; // minutes
    private String notes; // journal
    private Double sleepHours;
    private Double heightCm;
    private Double weightKg;
    private Double bmi;

    public WellnessLog() {}

    public WellnessLog(int logId, int userId, Date logDate, int mood, Integer stressLevel, String activity, Integer activityDuration, String notes,
                       Double sleepHours, Double heightCm, Double weightKg, Double bmi) {
        this.logId = logId;
        this.userId = userId;
        this.logDate = logDate;
        this.mood = mood;
        this.stressLevel = stressLevel;
        this.activity = activity;
        this.activityDuration = activityDuration;
        this.notes = notes;
        this.sleepHours = sleepHours;
        this.heightCm = heightCm;
        this.weightKg = weightKg;
        this.bmi = bmi;
    }

    public int getLogId() { return logId; }
    public void setLogId(int logId) { this.logId = logId; }
    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }
    public Date getLogDate() { return logDate; }
    public void setLogDate(Date logDate) { this.logDate = logDate; }
    public int getMood() { return mood; }
    public void setMood(int mood) { this.mood = mood; }
    public Integer getStressLevel() { return stressLevel; }
    public void setStressLevel(Integer stressLevel) { this.stressLevel = stressLevel; }
    public String getActivity() { return activity; }
    public void setActivity(String activity) { this.activity = activity; }
    public Integer getActivityDuration() { return activityDuration; }
    public void setActivityDuration(Integer activityDuration) { this.activityDuration = activityDuration; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Double getSleepHours() { return sleepHours; }
    public void setSleepHours(Double sleepHours) { this.sleepHours = sleepHours; }
    public Double getHeightCm() { return heightCm; }
    public void setHeightCm(Double heightCm) { this.heightCm = heightCm; }
    public Double getWeightKg() { return weightKg; }
    public void setWeightKg(Double weightKg) { this.weightKg = weightKg; }
    public Double getBmi() { return bmi; }
    public void setBmi(Double bmi) { this.bmi = bmi; }
}
