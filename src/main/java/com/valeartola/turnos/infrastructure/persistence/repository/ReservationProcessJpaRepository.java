package com.valeartola.turnos.infrastructure.persistence.repository;

import com.valeartola.turnos.domain.model.ReservationStatus;
import com.valeartola.turnos.infrastructure.persistence.entity.ReservationProcessEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReservationProcessJpaRepository extends JpaRepository<ReservationProcessEntity, Long> {

    Optional<ReservationProcessEntity> findByIdAndUserId(Long id, Long userId);

    Optional<ReservationProcessEntity> findByReservationProcessId(String reservationProcessId);

    List<ReservationProcessEntity> findByUserIdOrderByAppointmentDateDescStartTimeDesc(Long userId);

    List<ReservationProcessEntity> findByStatusIn(Collection<ReservationStatus> statuses);
}