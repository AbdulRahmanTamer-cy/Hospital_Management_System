package com.careflow.enums;

/** Triage priority of a patient waiting in the queue. Higher weight is seen first. */
public enum QueuePriority {
    NORMAL("Normal", 0),
    HIGH("High", 1),
    URGENT("Urgent", 2);

    private final String label;
    private final int weight;

    QueuePriority(String label, int weight) {
        this.label = label;
        this.weight = weight;
    }

    public String label() {
        return label;
    }

    public int weight() {
        return weight;
    }
}
