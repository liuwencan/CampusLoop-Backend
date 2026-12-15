package cn.lwccxy.campusloop.ai.mapper;

import cn.lwccxy.campusloop.ai.domain.entity.AiConversation;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface AiConversationMapper extends BaseMapper<AiConversation> {
    /** 在 SQL 中同时限制归属，避免锁住其他用户的会话。 */
    @Select("SELECT * FROM ai_conversation WHERE id=#{id} AND user_id=#{userId} FOR UPDATE")
    AiConversation lockOwned(@Param("userId") long userId, @Param("id") long id);

    @Select("SELECT * FROM ai_conversation WHERE user_id=#{userId} "
            + "ORDER BY update_time DESC, id DESC LIMIT #{size} OFFSET #{offset}")
    List<AiConversation> listOwned(@Param("userId") long userId, @Param("size") int size,
                                    @Param("offset") long offset);

    @Select("SELECT COUNT(*) FROM ai_conversation WHERE user_id=#{userId}")
    long countOwned(long userId);

    /** 与消息插入处于同一事务；增量更新计数，避免并发读改写覆盖。 */
    @Update("UPDATE ai_conversation SET message_count=message_count+#{count}, update_time=#{time} "
            + "WHERE id=#{id} AND user_id=#{userId}")
    int addMessages(@Param("userId") long userId, @Param("id") long id, @Param("count") int count,
                    @Param("time") LocalDateTime time);
}
