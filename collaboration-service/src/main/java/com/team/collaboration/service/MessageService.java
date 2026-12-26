package com.team.collaboration.service;

import com.team.collaboration.dto.MessageHistoryResponse;
import com.team.collaboration.dto.MessageResponse;
import com.team.collaboration.entity.Message;
import com.team.collaboration.repository.MessageRepository;
import com.team.collaboration.security.ChatActor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.UUID;

@Service
public class MessageService {
    private final ConversationAccess access;
    private final ParticipantService participants;
    private final MessageRepository messages;

    private final org.springframework.context.ApplicationEventPublisher events;

    private final InboxWriter inbox;
    public MessageService(InboxWriter inbox, org.springframework.context.ApplicationEventPublisher events, ConversationAccess access, ParticipantService participants, MessageRepository messages) {
        this.inbox = inbox;
        this.events = events;
        this.access = access;
        this.participants = participants;
        this.messages = messages;
    }

    @Transactional
    public MessageResponse send(ChatActor actor, UUID id, String content) {
        var c = access.load(id, true);
        var members = access.requireReader(c, actor);
        if (ConversationAccess.isGeneral(c)) {
            // The FK on messages requires a local sender row, even in an open project channel.
            participants.activate(c, actor.userId());
        }
        var message = new Message(c, actor.userId(), content);
        messages.findFirstByConversation_IdOrderBySentAtDescIdDesc(id).ifPresent(previous -> message.orderAfter(previous.getSentAt()));
        var saved = ChatMapper.message(messages.saveAndFlush(message));
        inbox.message(c,saved.id(),actor.userId(),members);
        events.publishEvent(saved);
        return saved;
    }

    @Transactional(readOnly = true)
    public MessageHistoryResponse history(ChatActor actor, UUID id, int size, Instant beforeSentAt, UUID beforeId) {
        var page = ChatInputs.page(0, size);
        if ((beforeSentAt == null) != (beforeId == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le curseur exige beforeSentAt et beforeId.");
        }
        access.requireReader(access.load(id, false), actor);
        var found = beforeId == null ? messages.findByConversation_IdOrderBySentAtDescIdDesc(id, page)
                : messages.findBeforeCursor(id, beforeSentAt, beforeId, page);
        var items = found.map(ChatMapper::message).getContent();
        var cursor = found.hasNext() ? items.getLast() : null;
        return new MessageHistoryResponse(items, found.hasNext(),
                cursor == null ? null : cursor.sentAt(), cursor == null ? null : cursor.id());
    }
}
