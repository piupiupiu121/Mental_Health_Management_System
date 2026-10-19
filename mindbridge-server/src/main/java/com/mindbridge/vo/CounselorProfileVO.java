package com.mindbridge.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 当前疏导师的资料与排班设置。 */
@Data
public class CounselorProfileVO {

    private Long counselorId;
    private String nickname;
    private String avatar;
    private List<String> specialties;
    private String introduction;
    private Integer experienceYears;
    private List<String> consultationModes;
    private LocalDateTime updateTime;
}
