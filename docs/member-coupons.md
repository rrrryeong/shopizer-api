# 신규 회원 정액 쿠폰

## 배포와 정책

`sm-core/src/main/resources/db/20261206-member-coupons.sql`을 먼저 적용한다. 기존 운영 DB에는 Hibernate `update`에 의존하지 않고 변경 스크립트를 적용한다. 스크립트는 1회 실행용이며 운영 DB 백업 후 적용한다. 기존 쿠폰 데이터가 생긴 이후에는 테이블을 삭제해 롤백하지 않는다.

가입 쿠폰 여러 장을 발급하는 버전은 이어서 `20261207-signup-coupon-bundle-h2-postgresql.sql`(H2/PostgreSQL) 또는 `20261207-signup-coupon-bundle-mysql.sql`(MySQL 8)을 적용한다. 기존 정책·발급 쿠폰을 유지하면서 여러 정책을 활성화할 수 있도록 제약을 변경하고, 중복 발급 제약을 고객·정책·발급 사유별로 유지한다.

모든 API는 기존 `store` 매장 선택 방식과 인증 헤더를 사용한다. 관리자 API는 관리자 그룹과 대상 매장 권한을 모두 검사한다. 정책은 비활성으로 생성된다. 활성 정책이 없거나 발급 기간 밖이면 가입만 성공한다. 정책 변경·비활성화는 이미 발급된 쿠폰 조건을 변경하지 않는다.

| 메서드 | `/api/v1` 이하 경로 | 기능 |
| --- | --- | --- |
| POST / GET | `/private/coupon-policies` | 정책 생성 / 목록 |
| GET / PUT | `/private/coupon-policies/{id}` | 정책 조회 / 수정 |
| PUT | `/private/coupon-policies/{id}/active` | `{"active":true}` 또는 `false` |
| GET | `/auth/customer/coupons?status=AVAILABLE` | 본인 쿠폰. 상태 필터 생략 가능 |
| PUT | `/auth/cart/{code}/coupon` | `{"customerCouponId":"쿠폰 UUID"}` 선택 |
| DELETE | `/auth/cart/{code}/coupon` | 선택 해제 |
| GET | `/private/coupons` | 매장별 발급 내역 |
| GET | `/private/coupon-history` | 발급·예약·사용·해제·복원 이력 |
| GET | `/private/coupon-attempts` | RESERVED / UNKNOWN 결제 시도 |
| POST | `/private/coupon-attempts/{id}/resolve` | 외부 결제 결과 확인 후 재조정 |
| POST | `/private/orders/{id}/refund` | `{"amount":1000}` 부분 환불, 본문 생략 시 남은 금액 전액 환불 |
| POST | `/private/coupons/orders/{id}/restore` | 취소·전액 환불 주문의 복원 재처리 |

관리자 발급·이력·결제 시도 조회는 `page=0&count=20`을 사용하며 `count`는 1~100이다.
정책 생성·수정 본문 예시:

```json
{
  "name": "신규 가입 환영 쿠폰",
  "discountAmount": 5000,
  "minimumAmount": 30000,
  "validDays": 7,
  "startsAt": "2026-12-01T00:00:00Z",
  "endsAt": "2027-01-01T00:00:00Z"
}
```

금액은 매장 통화이며 통화의 소수 자릿수를 넘는 입력을 거절한다. 발급 기간은 `[startsAt, endsAt)`, 사용 기간은 `[issuedAt, expiresAt)`이다. 유효 일수는 발급 시각부터 24시간 단위, 최대 3650일이다. 매장별로 여러 정책을 활성화할 수 있으며 가입 시 발급 기간에 포함되는 활성 정책의 쿠폰을 모두 발급한다.

일반 `/customer/register` 가입에서만 계정·정책별 1회 발급한다. 회원 생성과 모든 쿠폰 발급은 같은 트랜잭션이다. 가입 응답의 `welcomeCoupons` 배열에 발급된 쿠폰을 반환하며 기존 `welcomeCoupon` 필드는 첫 쿠폰을 반환한다. 관리자 생성, 비회원 주문 중 고객 생성, 기존 계정 수정에는 발급하지 않는다. 탈퇴 후 새 계정 생성과 다중 계정 방지는 제공하지 않는다.

로컬 H2 기본 상점에는 3,000원 할인(최소 주문 금액 없음)과 5,000원 할인(상품 합계 50,000원 이상) 정책을 생성한다. 둘 다 가입 후 30일 유효하며 기존 정책 이름이 존재하면 중복 생성하지 않는다. 두 쿠폰을 보유할 수 있지만 한 주문에 동시에 적용하지 않는다.

## 장바구니와 주문

장바구니가 로그인 회원에게 귀속되어 있어야 선택할 수 있다. 내 쿠폰 상태는 `AVAILABLE`, `RESERVED`, `USED`, `EXPIRED`이며 관리자 발급 응답의 `effectiveStatus`는 시각에 따른 만료를 반영한다. 기존 `promoCode`와 회원 쿠폰은 동시에 적용할 수 없다. 상품 자체 할인가는 허용한다.

배송비·세금·부가 일회성 비용을 제외한 상품 가격×수량 합계로 최소 금액을 검증한다. 할인액은 그 상품 합계를 넘지 않는다. 쿠폰으로 최종 금액이 0이 되면 외부 결제를 호출하지 않고 주문을 접수한다. 쿠폰 할인은 주문 합계에서 한 번만 차감하며, 상품별 배분액을 세금 계산에 사용한다. 통화 최소 단위의 반올림 잔여분은 장바구니 상품 순서로 배분한다. `ORDER_PRODUCT.COUPON_DISCOUNT`는 상품 행 전체 수량에 배분된 금액이다. 부분 환불 계산 시 이 금액을 수량 비례로 차감해야 하며, 환불 API는 상품 단위가 아닌 금액 입력 방식이다. 환불 요청은 남은 실제 결제액을 초과할 수 없다.

쿠폰 주문은 기존 인증된 `/auth/cart/{code}/checkout` 본문에 `paymentAttemptId`를 추가한다. 8~100자의 영문·숫자·`_`·`-` 식별자를 사용한다. 요청 전 UUID를 생성하고 네트워크 재시도에는 같은 값을 유지한다. 비회원 checkout에서는 회원 쿠폰을 사용할 수 없다.

```json
{
  "paymentAttemptId": "a2c565bc-3722-434c-85a3-e8c0ed274e91",
  "payment": { "amount": "25000", "paymentModule": "기존 모듈 설정 사용" }
}
```

위 예시는 추가 필드 설명용이며 나머지 주문·결제 필드는 기존 checkout 계약을 따른다. 장바구니 응답에는 `customerCouponId`가 포함된다. 가격·수량·조건이 바뀌면 결제 전에 재계산하며 검증 실패 시 다시 장바구니를 조회한다.

결제 직전에 DB 잠금으로 사용을 예약한다. 정상 주문 접수 후 `USED`로 바뀐다. 완료한 결제 시도의 동일 요청은 원래 주문을 반환하며 다시 결제하지 않는다. 명시적인 결제 거절·검증 오류는 예약을 해제한다. 타임아웃, 분류되지 않은 결제 오류, 결제 후 주문 저장 실패는 UNKNOWN으로 유지한다. 프로세스 중단으로 RESERVED가 남는 경우도 재조정 대상으로 조회된다. 외부 결제 호출과 로컬 DB는 하나의 원자적 트랜잭션이 아니므로 UNKNOWN에는 자동 재결제·시간 기반 자동 해제를 하지 않는다.

## 취소·환불과 재조정

전체 CANCELED 확정 또는 환불 후 남은 결제액이 0일 때 원래 유효기간이 남은 쿠폰을 복원한다. 부분 취소·환불 및 일반 REFUNDED 상태 표시만으로는 복원하지 않는다. 복원은 주문 변경 트랜잭션 커밋 이후 실행한다. 만료 쿠폰은 EXPIRED로 유지하며 중복 호출은 추가 발급·복원을 일으키지 않는다.

1. `Signup coupon issuance failed` 로그는 가입 롤백을 의미한다. 원인을 해결한 뒤 가입을 재시도한다.
2. `Coupon payment attempt ... status=UNKNOWN` 로그 또는 결제 시도 조회에서 미확정 건을 확인한다. 최근 진행 중인 RESERVED 요청은 즉시 처리하지 않는다. 결제 작업이 종료되었음을 확인한다.
3. 결제사에서 청구 없음/최종 거절이 확인된 경우에만 resolve를 `{"status":"RELEASED","evidence":"확인 담당자·결제사 조회 참조"}`로 호출한다. 다음 결제는 새로운 `paymentAttemptId`를 사용한다.
4. 청구 성공과 일치하는 주문이 저장되어 있으면 `{"status":"COMPLETED","orderId":123,"evidence":"확인 담당자·결제사 거래 참조"}`로 연결한다. 매장·고객·장바구니·쿠폰 할인 행을 검증한다.
5. 청구됐지만 주문이 없는 경우 예약을 유지하고 기존 주문/결제 복구 절차로 주문을 복구하거나 결제사에서 취소를 확정한 뒤 해제한다. 이 API는 결제사 조회·취소나 유실 주문의 자동 재생성을 수행하지 않는다.
6. `Coupon completion requires reconciliation` 로그는 결제와 저장된 주문을 확인한 뒤 COMPLETED 재조정으로 마무리한다.
7. `Coupon restoration requires reconciliation` 로그는 저장된 취소·환불 주문에 대해 restore API를 재호출한다. 복원은 여러 번 실행해도 안전하다.

고객 쿠폰 API는 `code`를 포함한 400(입력), 403(장바구니 소유권), 404(대상 없음), 409(상태 충돌) 오류를 반환한다. 기존 checkout의 일반 실패 응답 형식은 유지한다.

## 검증

프로젝트 루트에서 `./mvnw -Dtest='Coupon*Test' -Dsurefire.failIfNoSpecifiedTests=false test`로 쿠폰 테스트를 실행한다. H2 기반 발급·DB 제약·동시성·트랜잭션 테스트와 주문/환불 서비스 및 API 테스트를 포함한다. 외부 결제 모듈은 테스트 대역을 사용하므로 실제 결제사 샌드박스에서 결제 성공·명시적 거절·타임아웃·전액/부분 환불을 확인한 뒤 정책을 활성화한다.
