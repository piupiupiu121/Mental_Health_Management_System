package com.mindbridge.service;

import com.mindbridge.entity.AlertRecord;

/** 疏导师实时预警推送。 */
public interface CounselorAlertPushService {

    void push(AlertRecord alert);
}
