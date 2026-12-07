package com.salesmanager.core.business.repositories.coupon;

import com.salesmanager.core.model.coupon.CouponHistory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CouponHistoryRepository extends JpaRepository<CouponHistory, String> {
    org.springframework.data.domain.Page<CouponHistory> findByStoreIdOrderByCreatedAtDesc(Integer storeId, org.springframework.data.domain.Pageable page);
}
