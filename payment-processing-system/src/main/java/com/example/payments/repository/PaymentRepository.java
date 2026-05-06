package com.example.payments.repository;

import com.example.payments.domain.Payment;
import com.example.payments.domain.PaymentStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import javax.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends JpaRepository<Payment, String> {

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    Optional<Payment> findByProviderPaymentId(String providerPaymentId);

    @Lock(LockModeType.OPTIMISTIC)
    @Query("select p from Payment p where p.id = :id")
    Optional<Payment> findForUpdate(@Param("id") String id);

    @Query("select p from Payment p where p.status in :statuses and p.nextAttemptAt <= :now order by p.createdAt asc")
    List<Payment> findDuePayments(@Param("statuses") List<PaymentStatus> statuses, @Param("now") Instant now);
}
