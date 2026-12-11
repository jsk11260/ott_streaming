import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
    stages: [
        { duration: '5s', target: 100 },  // 5초 동안 가상 유저 100명까지 증가
        { duration: '20s', target: 300 }, // 20초 동안 300명 동시 접속 유지
        { duration: '5s', target: 0 },    // 5초 동안 서서히 종료
    ],
    thresholds: {
        http_req_failed: ['rate<0.01'],   // 에러율 1% 미만 목표
        http_req_duration: ['p(95)<200'], // 상위 95% 요청 200ms 이내 응답 목표
    },
};

// 테스트 시작 전 1회 실행: 가입 -> 로그인 -> PREMIUM 이용권 전환
export function setup() {
    const email = `k6user_${Date.now()}@ott.com`;
    const password = 'password123';
    const jsonHeaders = { 'Content-Type': 'application/json' };

    // 1. 회원가입
    http.post('http://localhost:8080/api/v1/auth/signup', JSON.stringify({
        email: email,
        password: password,
        nickname: 'k6테스터'
    }), { headers: jsonHeaders });

    // 2. 로그인 후 JWT 토큰 추출
    const loginRes = http.post('http://localhost:8080/api/v1/auth/login', JSON.stringify({
        email: email,
        password: password
    }), { headers: jsonHeaders });

    const token = loginRes.json().data.accessToken;

    // 3. 이용권을 PREMIUM으로 변경 (FREE 제한 해제)
    http.patch('http://localhost:8080/api/v1/auth/plan', JSON.stringify({
        planType: 'PREMIUM'
    }), {
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${token}`
        }
    });

    return { token: token };
}

// 가상 유저 300명이 30초간 반복 실행하는 구간
export default function (data) {
    const deviceId = `Device-${__VU}`;
    const episodeId = 1; // DB에 실제 존재하는 에피소드 ID로 맞춰주세요
    const currentSeconds = Math.floor(Math.random() * 600) + 1;

    const url = `http://localhost:8080/api/v1/streaming/${episodeId}/heartbeat?deviceId=${deviceId}&seconds=${currentSeconds}`;
    const params = {
        headers: {
            'Authorization': `Bearer ${data.token}`
        }
    };

    const res = http.post(url, null, params);

    check(res, {
        'is status 200': (r) => r.status === 200,
    });

    sleep(0.5);
}