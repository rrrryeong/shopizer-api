package com.salesmanager.core.business.repositories.coupon;

import com.salesmanager.core.model.coupon.CouponPolicy;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CouponPolicyRepository extends JpaRepository<CouponPolicy, String> {
    java.util.List<CouponPolicy> findByStoreIdOrderByNameAsc(Integer storeId);
    java.util.List<CouponPolicy> findByStoreIdAndActiveTrue(Integer storeId);
}
