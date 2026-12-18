package com.careflow.model;

/** Hospital wide configuration editable by administrators. Stored as a single record. */
public class SystemSettings implements Identifiable {

    public static final String SINGLETON_ID = "settings";

    private String id = SINGLETON_ID;
    private String hospitalName = "CareFlow General Hospital";
    private String queueStrategy = "priority-first";
    private int maxMissedCalls = 2;

    @Override
    public String getId() {
        return id;
    }

    public String getHospitalName() {
        return hospitalName;
    }

    public void setHospitalName(String hospitalName) {
        this.hospitalName = hospitalName;
    }

    /** Key of the active queue ordering strategy. */
    public String getQueueStrategy() {
        return queueStrategy;
    }

    public void setQueueStrategy(String queueStrategy) {
        this.queueStrategy = queueStrategy;
    }

    /** How many unanswered calls send a patient to no-show instead of back to the queue. */
    public int getMaxMissedCalls() {
        return maxMissedCalls;
    }

    public void setMaxMissedCalls(int maxMissedCalls) {
        this.maxMissedCalls = maxMissedCalls;
    }
}
