package com.healthrecord.healthrecord.repository;

import com.healthrecord.healthrecord.entity.ChatRoom;
import com.healthrecord.healthrecord.entity.Message;
import com.healthrecord.healthrecord.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface MessageRepository extends JpaRepository<Message, Long> {
    
    List<Message> findByChatRoomOrderBySentAtAsc(ChatRoom chatRoom);

    Message findFirstByChatRoomOrderBySentAtDesc(ChatRoom chatRoom);

    long countByChatRoomAndReceiverAndIsReadFalse(ChatRoom chatRoom, User receiver);

    @Modifying
    @Query("UPDATE Message m SET m.isRead = true WHERE m.chatRoom = :chatRoom AND m.receiver = :receiver AND m.isRead = false")
    int markMessagesAsRead(@Param("chatRoom") ChatRoom chatRoom, @Param("receiver") User receiver);
}
