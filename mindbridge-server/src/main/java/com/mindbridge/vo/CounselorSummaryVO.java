package com.mindbridge.vo;

import lombok.Data;

import java.util.List;

/** 来访者可预约的疏导师简要信息。 */
@Data
public class CounselorSummaryVO {

    private Long id;
    private String username;
    private String nickname;
    private String avatar;
    private List<String> specialties;
    private String introduction;
    private Integer experienceYears;
    private List<String> consultationModes;
    private Boolean scheduleConfigured;
}
