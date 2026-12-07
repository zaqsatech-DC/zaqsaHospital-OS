package com.zaqsa.hospital.appointment.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "queue_events", indexes = {
        @Index(name = "idx_qevent_tenant_session", columnList = "tenant_id, session_id, at"),
        @Index(name = "idx_qevent_token", columnList = "token_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QueueEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "token_id")
    private Long tokenId;

    @Column(name = "session_id", nullable = false)
    private Long sessionId;

    @Column(name = "action", nullable = false, length = 64)
    private String action;

    @Column(name = "from_status", length = 32)
    private String fromStatus;

    @Column(name = "to_status", length = 32)
    private String toStatus;

    @Column(name = "by_user_id", length = 100)
    private String byUserId;

    @CreationTimestamp
    @Column(name = "at", updatable = false)
    private LocalDateTime at;
}
