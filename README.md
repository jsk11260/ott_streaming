# 🎬 OTT Streaming Service

**비동기 HLS 영상 인코딩**과 **Redis 기반 세션·시청 위치 관리**를 구현한 1인 OTT 스트리밍 백엔드 프로젝트입니다.

---

## 🛠 Tech Stack
* **Backend:** Java 17, Spring Boot, Spring Security, Spring Data JPA
* **DB & Cache:** MySQL 8.0, Redis
* **Media & Infra:** FFmpeg, Docker, Docker Compose
* **Test:** k6 (부하 테스트)

---

## ✨ 핵심 기능
* **비동기 HLS 인코딩:** 영상 업로드 시 `@Async` + `FFmpeg`로 백그라운드 변환을 처리해 API 응답 지연 방지
* **동시 시청 기기 제어:** Redis `Sorted Set`에 활동 시각을 기록해 이용권별 동시 접속 인원 제한 및 미활동 세션 자동 정리
* **이어보기 (Write-back):** 빈번한 시청 위치 갱신(Heartbeat)을 Redis에 먼저 저장하고, 1분 주기로 MySQL에 일괄 반영해 DB 부하 감소
* **인증 및 권한:** Spring Security + JWT 기반 로그인 및 관리자 콘텐츠 API 권한 분리

---

## 🏗 시스템 흐름
영상 업로드 → 원본 파일 저장 → 에피소드 생성(PROCESSING)
            → 비동기 FFmpeg 변환 → HLS 재생 목록 / 세그먼트 생성

재생 요청 → JWT 인증 → 이용권·기기 수 확인 → 스트리밍 URL 및 마지막 시청 위치 반환
시청 중 heartbeat → Redis에 세션·시청 위치 기록 → 주기적으로 MySQL에 반영

---

## 🚀 실행 방법
```bash
# 1. 저장소 클론
git clone https://github.com
cd ott_streaming

# 2. MySQL & Redis 실행
docker-compose up -d

# 3. 서버 실행 (사전 필수: Java 17+, FFmpeg 설치)
./gradlew bootRun
```

---

## 🔍 트러블슈팅 & 개선 과제

### 해결한 문제
* **영상 변환 지연 해결:** 동기 인코딩으로 인한 타임아웃 문제를 `@Async` 비동기 스레드 분리로 해결
* **DB 쓰기 부하 완화:** 0.5초마다 들어오는 시청 위치 갱신 요청을 Redis에 모았다가 한 번에 DB에 반영(Write-back)하여 성능 확보

### 향후 개선 방향
* **동시성 제어:** Redis 기기 등록 시 경쟁 상태(Race Condition) 방지를 위해 **Lua Script 또는 분산 락** 적용 예정
* **스토리지 확장:** 로컬에 저장되는 영상 파일을 **AWS S3 + CloudFront** 구조로 개선 예정

---

## 📊 성능 테스트 (k6)
* **조건:** 300 VU, 0.5초 간격 Heartbeat API 호출 (총 10,087건)
* **결과:** 평균 응답 시간 **2.29ms** / p95 **6.77ms** / 실패율 **0.00%**

---

## 📌 주요 API

| Method | Endpoint | 설명 |
| :--- | :--- | :--- |
| `POST` | `/api/v1/auth/login` | 로그인 및 JWT 발급 |
| `POST` | `/api/v1/contents/upload` | 콘텐츠 및 영상 업로드 |
| `POST` | `/api/v1/streaming/{episodeId}/play` | 스트리밍 재생 요청 |
| `POST` | `/api/v1/streaming/{episodeId}/heartbeat` | 시청 위치 갱신 |
