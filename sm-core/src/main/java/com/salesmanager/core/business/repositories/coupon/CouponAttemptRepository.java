package com.salesmanager.core.business.repositories.coupon;

import com.salesmanager.core.model.coupon.CouponAttempt;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CouponAttemptRepository extends JpaRepository<CouponAttempt, String> {
    java.util.Optional<CouponAttempt> findByStoreIdAndRequestKey(Integer storeId, String requestKey);
    java.util.Optional<CouponAttempt> findByOrderId(Long orderId);
    org.springframework.data.domain.Page<CouponAttempt> findByStoreIdAndStatusIn(Integer storeId, java.util.Collection<String> status, org.springframework.data.domain.Pageable page);
    @org.springframework.data.jpa.repository.Lock(javax.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select a from CouponAttempt a where a.id = ?1")
    java.util.Optional<CouponAttempt> lockById(String id);
}
