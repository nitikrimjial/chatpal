package com.chatpal.message;

import java.time.Instant;

/**
 * A message as sent to the browser. It names the sender, who may have left the conversation since. Messages without
 * text are sent too, because pages count on unbroken numbers.
 *
 * @param editedAt null if the text was never changed
 * @param deleted whether the sender deleted it for everyone
 * @param hidden whether the person it is sent to deleted it for themselves
 */
public record MessageView(long id, long conversationId, long seq, long senderId, String senderName, String content,
        Instant sentAt, Instant editedAt, boolean deleted, boolean hidden) {

    public static MessageView of(Message message, boolean hidden) {
        return new MessageView(message.getId(), message.getConversation().getId(), message.getSeq(),
                message.getSender().getId(), message.getSender().getDisplayName(), hidden ? "" : message.getContent(),
                message.getSentAt(), hidden ? null : message.getEditedAt(), message.isDeleted(), hidden);
    }
}
