package com.mindbridge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mindbridge.entity.AlertRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 预警记录 Mapper
 */
@Mapper
public interface AlertRecordMapper extends BaseMapper<AlertRecord> {

    /** 仅在尚未分配时写入疏导师，避免并发分发覆盖已有归属。 */
    @Update("UPDATE alert_record SET assigned_counselor_id = #{counselorId}, assigned_at = NOW(), update_time = NOW() " +
            "WHERE id = #{alertId} AND assigned_counselor_id IS NULL")
    int assignCounselorIfUnassigned(@Param("alertId") Long alertId,
                                    @Param("counselorId") Long counselorId);

    /** 原子接警，避免多个疏导师并发认领时互相覆盖。 */
    @Update("UPDATE alert_record SET assigned_counselor_id = #{counselorId}, status = 'processing', " +
            "handled_at = NOW(), update_time = NOW() WHERE id = #{alertId} AND status = 'pending' " +
            "AND (assigned_counselor_id IS NULL OR assigned_counselor_id = #{counselorId})")
    int claimAlertIfAvailable(@Param("alertId") Long alertId,
                              @Param("counselorId") Long counselorId);

    /** 仅释放仍由预期疏导师持有的待接警预警，避免覆盖并发接警结果。 */
    @Update("UPDATE alert_record SET assigned_counselor_id = NULL, assigned_at = NULL, update_time = NOW() " +
            "WHERE id = #{alertId} AND status = 'pending' AND assigned_counselor_id = #{counselorId}")
    int releaseAssignmentIfUnchanged(@Param("alertId") Long alertId,
                                     @Param("counselorId") Long counselorId);

    /** 当前疏导师将处理中案例原子转派给另一位疏导师。 */
    @Update("UPDATE alert_record SET assigned_counselor_id = #{targetCounselorId}, assigned_at = NOW(), " +
            "status = 'processing', update_time = NOW() WHERE id = #{alertId} AND status = 'processing' " +
            "AND assigned_counselor_id = #{fromCounselorId}")
    int transferAssignmentIfOwned(@Param("alertId") Long alertId,
                                  @Param("fromCounselorId") Long fromCounselorId,
                                  @Param("targetCounselorId") Long targetCounselorId);
}
