package com.careflow.repository;

/** A store whose full state can be captured and put back, used to roll back failed operations. */
public interface Snapshotable {

    Object snapshot();

    void restore(Object snapshot);
}
