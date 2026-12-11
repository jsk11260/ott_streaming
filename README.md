# 🎬 OTT Streaming Service

> **비동기 HLS 영상 인코딩과 Redis 기반 세션·시청 위치 관리를 구현한 1인 OTT 스트리밍 백엔드 프로젝트**

영상 업로드부터 FFmpeg를 활용한 HLS 스트리밍 변환, 이용권별 동시 시청 기기 제어, Write-back 패턴 기반의 이어보기 기능까지 OTT 서비스의 핵심 백엔드 파이프라인을 설계하고 구현했습니다.

---

## 🛠 Tech Stack

* **Backend:** Java 25, Spring Boot 4.2.0, Spring Security, Spring Data JPA
* **Database & Cache:** MySQL 8.0, Redis
* **Media & Infra:** FFmpeg (HLS Encoding), Docker, Docker Compose
* **Test & Docs:** k6 (Load Testing), HTTP Client (`test.http`)
* **Frontend:** HTML5, CSS3, Vanilla JavaScript

---

## 🏗 System Architecture & Flow

### 1. 영상 업로드 및 비동기 HLS 변환
```text
[Client] ──(POST /upload)──▶ [Spring Boot] ──▶ 원본 파일 저장 & Episode 생성 (PROCESSING)
                                  │
                                  └──(@Async)──▶ [FFmpeg] ──▶ 10초 단위 HLS 세그먼트(.ts) & 재생목록(.m3u8) 생성
                                                                 └── 완료/실패에 따라 상태 업데이트 (READY / FAILED)
```

### 2. 재생 요청 및 실시간 시청 위치 동기화 (Write-back)
```text
[Client] ──(POST /play)───▶ [JWT 인증] ──▶ [Redis Sorted Set] 동시 시청 기기 수 검증 ──▶ 스트리밍 URL 반환
[Client] ──(Heartbeat)────▶ [Redis] 세션 활동 시각 갱신 & 재생 위치 임시 저장
                                  │
                             (1분 주기 Scheduler)
                                  ▼
                             [MySQL] 변경된 시청 위치 일괄 반영 (DB 부하 최소화)
```

---

## ✨ Key Features

* **회원 인증 및 권한 제어:** Spring Security + JWT(Bearer Token) 기반 인증 구현 및 관리자 전용 콘텐츠 관리 API 권한 분리
* **비동기 영상 인코딩 파이프라인:** `@Async`와 `FFmpeg`를 연동하여 대용량 영상 업로드 시 API 응답 지연을 방지하고 백그라운드에서 H.264/AAC HLS 변환 수행
* **동시 시청 기기 수 제한:** Redis `Sorted Set`에 사용자별 기기 활동 시각(Timestamp)을 기록하여 이용권 등급별 최대 동시 접속 기기 수 제어 및 비정상 종료 세션(30초 미활동) 자동 정리
* **이어보기 및 시청 이력 관리:** 빈번하게 발생하는 Heartbeat(재생 위치 갱신) 요청을 Redis에 우선 기록한 뒤, 스케줄러를 통해 주기적으로 MySQL에 반영하는 Write-back 전략 적용

---

## 🚀 Getting Started

### Prerequisites
* Java 17+
* Docker & Docker Compose
* FFmpeg (로컬 환경 변수 등록 필요)

### Installation & Run

1. **저장소 클론**
   ```bash
   git clone https://github.com
   cd ott_streaming
   ```

2. **인프라 실행 (MySQL & Redis)**
   ```bash
   docker-compose up -d
   ```

3. **애플리케이션 빌드 및 실행**
   ```bash
   ./gradlew bootRun
   ```
   > 실행 후 브라우저에서 `http://localhost:8080`으로 접속하여 사용자 및 관리자 화면을 테스트할 수 있습니다.

---

## 🔍 Technical Challenges & Troubleshooting

### 1. 대용량 영상 업로드 시 응답 지연 해결
* **문제:** 동기 방식으로 FFmpeg 인코딩을 처리할 경우, 변환이 끝날 때까지 HTTP 요청이 블로킹되어 타임아웃 및 사용자 경험 저하 발생.
* **해결:** 원본 파일 저장과 DB 메타데이터(`PROCESSING` 상태) 생성 후, `@Async` 비동기 스레드에서 FFmpeg 프로세스를 실행하도록 분리하여 업로드 즉시 에피소드 ID를 반환하도록 개선.

### 2. 빈번한 시청 위치 갱신으로 인한 RDBMS 부하 완화
* **문제:** 다수의 사용자가 재생 중 짧은 주기로 보내는 Heartbeat 요청을 매번 MySQL에 `UPDATE` 할 경우 디스크 I/O 및 커넥션 부하 급증 우려.
* **해결:** Redis에 최신 재생 위치와 변경된 키 목록(`Set`)을 먼저 기록하고, 1분 주기 스케줄러가 변경된 데이터만 MySQL에 일괄 반영(Write-back)하도록 설계. 조회 시에는 Redis를 우선 탐색(Cache-Aside)하여 응답 속도 향상.

### 3. 한계점 인식 및 향후 개선 방향 (Roadmap)
* **동시성 제어 (Race Condition):** 현재 Redis에서 활성 기기 정리·조회·등록이 여러 명령으로 분리되어 있어 동시 다발적 요청 시 이용권 한도를 초과할 가능성이 있음 → **Redis Lua Script 또는 분산 락(Redisson)**을 도입해 원자적(Atomic) 처리로 개선 예정.
* **데이터 정합성 보강:** 스케줄러 동기화 주기에 서버 장애가 발생할 경우 Redis 내 미반영 시청 위치 유실 가능성 존재 → Redis AOF 영속성 설정 및 동기화 트랜잭션 처리 보강 필요.
* **스토리지 확장성:** 현재 로컬 디스크에 저장되는 HLS 세그먼트 파일을 **AWS S3 + CloudFront(CDN)** 환경으로 이전하여 다중 서버(Scale-out) 확장성 확보 예정.

---

## 📊 Performance Test (k6)

Spring Security 및 JWT 인증이 적용된 환경에서 `k6`를 이용해 Heartbeat API 부하 테스트를 수행했습니다.

* **테스트 환경:** Windows 11, Intel Core i5-14600K, 32GB RAM (단일 로컬 PC 환경)
* **시나리오:** 최대 300 VU(관측 최대 295 VU)가 3단계 부하 구간(약 30초) 동안 0.5초 간격으로 `Heartbeat API` 호출 (`load-test.js`)
* **측정 결과:**
  * **총 요청 수:** 10,087건 (`327.71 req/s`)
  * **평균 응답 시간:** `2.29ms` / **p95:** `6.77ms` *(목표 기준 200ms 미만 달성)*
  * **HTTP 요청 실패율:** `0.00%` (10,084건 전수 200 OK 응답 확인)

---

## 📌 API Overview

| Method | Endpoint | Description | Auth |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/auth/signup` | 회원가입 | Public |
| `POST` | `/api/v1/auth/login` | 로그인 및 JWT 발급 | Public |
| `GET` | `/api/v1/contents` | 콘텐츠 목록 조회 | User |
| `POST` | `/api/v1/contents/upload` | 콘텐츠 및 영상 업로드 (HLS 비동기 변환) | Admin |
| `POST` | `/api/v1/streaming/{episodeId}/play` | 스트리밍 재생 요청 및 동시 접속 검증 | User |
| `POST` | `/api/v1/streaming/{episodeId}/heartbeat` | 시청 세션 유지 및 재생 위치 갱신 | User |
