package cn.lwccxy.campusloop.system.report.mapper;

import cn.lwccxy.campusloop.system.report.domain.entity.UserReport;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import org.apache.ibatis.annotations.*;

@Mapper
public interface UserReportMapper extends BaseMapper<UserReport> {
    @Select("SELECT * FROM user_report WHERE id=#{id} FOR UPDATE")
    UserReport selectForUpdate(long id);
}
