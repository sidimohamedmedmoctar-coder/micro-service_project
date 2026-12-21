package org.sid.creditservice.repositories;

import org.sid.creditservice.entities.CreditRequest;
import org.sid.creditservice.entities.CreditStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface CreditRequestRepository extends JpaRepository<CreditRequest, Long> {
    Optional<CreditRequest> findByReference(String reference);

    Optional<CreditRequest> findByConfirmationId(String confirmationId);

    List<CreditRequest> findByOwnerUserIdOrderByCreatedAtDesc(String userId);

    // Demandes déposées dans la période [from, to[, avec un filtre facultatif sur le statut
    @Query("""
            select c from CreditRequest c
            where c.createdAt >= :from and c.createdAt < :to and (:status is null or c.status = :status)
            order by c.createdAt desc""")
    List<CreditRequest> search(Instant from, Instant to, CreditStatus status);
}
