package cn.lwccxy.campusloop.business.chat.mapper;

import cn.lwccxy.campusloop.business.chat.domain.entity.ChatMessage;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

@Mapper
public interface ChatMessageMapper extends BaseMapper<ChatMessage> {
    @Select("SELECT * FROM chat_message WHERE id = #{id} AND conversation_id = #{conversationId} FOR UPDATE")
    ChatMessage lockInConversation(@Param("id") long id, @Param("conversationId") long conversationId);

    // send使用READ_COMMITTED，取得会话锁后可见前一个请求已提交的消息，且不锁不存在消息的间隙。
    @Select("SELECT * FROM chat_message WHERE conversation_id = #{conversationId} "
            + "AND sender_id = #{senderId} AND client_message_id = #{clientId}")
    ChatMessage findClient(@Param("conversationId") long conversationId,
                          @Param("senderId") long senderId, @Param("clientId") String clientId);

    @Data
    class UnreadRow {
        private Long conversationId;
        private long unreadCount;
    }

    @Select({"<script>",
            "SELECT conversation_id, COUNT(*) AS unread_count FROM chat_message",
            "WHERE receiver_id = #{userId} AND read_at IS NULL AND conversation_id IN",
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>",
            "GROUP BY conversation_id", "</script>"})
    List<UnreadRow> unreadByConversations(@Param("userId") long userId, @Param("ids") List<Long> ids);

    @Update("UPDATE chat_message SET read_at = #{time} WHERE conversation_id = #{conversationId} "
            + "AND receiver_id = #{readerId} AND id <= #{upToId} AND read_at IS NULL")
    int markRead(@Param("conversationId") long conversationId, @Param("readerId") long readerId,
                 @Param("upToId") long upToId, @Param("time") LocalDateTime time);
}
