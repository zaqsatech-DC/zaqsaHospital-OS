package com.zaqsa.hospital.hr.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "staff_rosters", uniqueConstraints = {
        @UniqueConstraint(name = "uq_roster_staff_date", columnNames = {"staff_id", "roster_date"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StaffRoster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "staff_id", nullable = false)
    private Long staffId;

    @Column(name = "shift_id", nullable = false)
    private Long shiftId;

    @Column(name = "roster_date", nullable = false)
    private LocalDate rosterDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private RosterStatus status = RosterStatus.SCHEDULED;

    @Column(name = "check_in")
    private LocalDateTime checkIn;

    @Column(name = "check_out")
    private LocalDateTime checkOut;

    @Column(name = "override_by")
    private Long overrideBy;

    @PrePersist
    void prePersist() {
        if (status == null) {
            status = RosterStatus.SCHEDULED;
        }
    }
}
