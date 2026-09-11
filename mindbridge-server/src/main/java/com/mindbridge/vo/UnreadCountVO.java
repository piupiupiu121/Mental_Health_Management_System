package com.mindbridge.vo;

import lombok.Data;

/**
 * 未读消息数 VO
 */
@Data
public class UnreadCountVO {

    private Integer count;

    public UnreadCountVO() {
    }

    public UnreadCountVO(Integer count) {
        this.count = count;
    }
}
