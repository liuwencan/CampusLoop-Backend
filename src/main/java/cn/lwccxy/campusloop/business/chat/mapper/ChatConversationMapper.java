package cn.lwccxy.campusloop.business.chat.mapper;

import cn.lwccxy.campusloop.business.chat.domain.entity.ChatConversation;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ChatConversationMapper extends BaseMapper<ChatConversation> {
    @Select("SELECT * FROM chat_conversation WHERE id = #{id} FOR UPDATE")
    ChatConversation lockById(@Param("id") long id);

    @Select("SELECT * FROM chat_conversation WHERE user_low_id = #{low} AND user_high_id = #{high} FOR UPDATE")
    ChatConversation findPairForUpdate(@Param("low") long low, @Param("high") long high);

    // 唯一键并发冲突时复用已有会话，避免先查后插产生重复会话。
    @Insert("INSERT INTO chat_conversation (user_low_id, user_high_id) VALUES (#{low}, #{high}) "
            + "ON DUPLICATE KEY UPDATE id = id")
    int ensurePair(@Param("low") long low, @Param("high") long high);

    @Select("SELECT COUNT(*) FROM chat_conversation WHERE user_low_id = #{userId} OR user_high_id = #{userId}")
    long countMine(@Param("userId") long userId);

    @Select("SELECT * FROM chat_conversation WHERE user_low_id = #{userId} OR user_high_id = #{userId} "
            + "ORDER BY COALESCE(last_message_at, created_at) DESC, id DESC LIMIT #{size} OFFSET #{offset}")
    List<ChatConversation> listMine(@Param("userId") long userId, @Param("size") int size, @Param("offset") long offset);

    @Update("UPDATE chat_conversation SET last_message_id = #{messageId}, last_message_at = #{time}, "
            + "updated_at = #{time} WHERE id = #{id}")
    int updateLast(@Param("id") long id, @Param("messageId") long messageId,
                   @Param("time") LocalDateTime time);
}
