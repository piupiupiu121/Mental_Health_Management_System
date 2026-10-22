package com.mindbridge.vo;

import lombok.Data;

import java.util.List;

/** 可接收转介的疏导师。 */
@Data
public class CounselorTransferTargetVO {

    private Long id;
    private String username;
    private String nickname;
    private List<String> specialties;
    private Long activeAlertCount;
}
