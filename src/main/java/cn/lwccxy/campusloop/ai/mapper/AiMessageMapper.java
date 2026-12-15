package cn.lwccxy.campusloop.ai.mapper;

import cn.lwccxy.campusloop.ai.domain.entity.AiMessage;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface AiMessageMapper extends BaseMapper<AiMessage> {
    /** 使用 (create_time, id) 稳定排序，与表上会话时间索引一致。 */
    @Select("SELECT * FROM ai_message WHERE conversation_id=#{conversationId} AND user_id=#{userId} "
            + "AND id<=#{upToId} ORDER BY create_time DESC, id DESC LIMIT #{size}")
    List<AiMessage> recent(@Param("userId") long userId, @Param("conversationId") long conversationId,
                           @Param("upToId") long upToId, @Param("size") int size);

    @Select("SELECT id FROM ai_message WHERE conversation_id=#{conversationId} AND user_id=#{userId} "
            + "ORDER BY create_time DESC, id DESC LIMIT 1")
    Long latestId(@Param("userId") long userId, @Param("conversationId") long conversationId);

    @Select("SELECT * FROM ai_message WHERE conversation_id=#{conversationId} AND user_id=#{userId} "
            + "AND role='TOOL' AND id<=#{upToId} ORDER BY create_time DESC, id DESC LIMIT #{size}")
    List<AiMessage> recentTools(@Param("userId") long userId, @Param("conversationId") long conversationId,
                                @Param("upToId") long upToId, @Param("size") int size);
}
