package com.mindbridge.service;

import com.mindbridge.entity.AlertRecord;

/** 疏导师实时预警推送。 */
public interface CounselorAlertPushService {

    /** 定向推送给指定疏导师。 */
    void pushToCounselor(Long counselorId, AlertRecord alert);

    /** 将未匹配到专长的预警广播到公共预警池。 */
    void pushToPublicPool(AlertRecord alert);
}
