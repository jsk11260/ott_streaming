import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
    stages: [
        { duration: '5s', target: 100 },  // 5초 동안 가상 유저 100명까지 증가
        { duration: '20s', target: 300 }, // 20초 동안 300명 동시 접속 유지 (피크 트래픽)
        { duration: '5s', target: 0 },    // 5초 동안 서서히 종료
    ],
    thresholds: {
        http_req_failed: ['rate<0.01'],   // 에러율 1% 미만 목표
        http_req_duration: ['p(95)<200'], // 상위 95% 요청이 200ms(0.2초) 이내 응답 목표
    },
};

export default function () {
    // 가상 유저 ID(1~300)와 기기 ID를 랜덤하게 생성하여 실제 다중 접속 재현
    const userId = __VU;
    const deviceId = `Device-${__VU}`;
    const episodeId = 1; // DB에 실제 존재하는 에피소드 ID로 맞춰주세요
    const currentSeconds = Math.floor(Math.random() * 600) + 1;

    const url = `http://localhost:8080/api/v1/streaming/${episodeId}/heartbeat?userId=${userId}&deviceId=${deviceId}&seconds=${currentSeconds}`;

    const res = http.post(url);

    check(res, {
        'is status 200': (r) => r.status === 200,
    });

    sleep(0.5); // 0.5초 간격으로 요청 반복
}