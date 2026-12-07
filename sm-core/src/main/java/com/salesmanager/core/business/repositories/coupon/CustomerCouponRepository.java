package com.salesmanager.core.business.repositories.coupon;

import com.salesmanager.core.model.coupon.CustomerCoupon;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerCouponRepository extends JpaRepository<CustomerCoupon, String> {
    java.util.List<CustomerCoupon> findByStoreIdAndCustomerIdOrderByIssuedAtDesc(Integer storeId, Long customerId);
    org.springframework.data.domain.Page<CustomerCoupon> findByStoreId(Integer storeId, org.springframework.data.domain.Pageable page);
    boolean existsByStoreIdAndCustomerIdAndReason(Integer storeId, Long customerId, String reason);
    boolean existsByStoreIdAndCustomerIdAndPolicyIdAndReason(Integer storeId, Long customerId, String policyId, String reason);
    @org.springframework.data.jpa.repository.Lock(javax.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select c from CustomerCoupon c where c.id = ?1")
    java.util.Optional<CustomerCoupon> lockById(String id);
}
