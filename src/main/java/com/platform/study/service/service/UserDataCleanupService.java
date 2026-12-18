package com.platform.study.service.service;

public interface UserDataCleanupService {

    /**
     * Deletes everything this service stores for the user. Safe to call again: data that is already gone is not an
     * error, so a redelivered event does no harm.
     */
    void deleteUserData(String userId);
}