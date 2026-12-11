package com.rightpick.jupas.service;

import com.rightpick.jupas.config.JupasBusinessConfig;
import com.rightpick.jupas.dto.JupasDtos.ProgrammeEvalDto;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * HiRAG 追分建议客户端（根据老板确认：LLM 接入使用 HiRAG）
 */
@Service
public class HiRagAdviceService {

    private final JupasBusinessConfig config;
    private final RestTemplate restTemplate = new RestTemplate();

    public HiRagAdviceService(JupasBusinessConfig config) {
        this.config = config;
    }

    public String generateAdvice(ProgrammeEvalDto eval) {
        if (config.getHiragEndpoint() == null || config.getHiragEndpoint().isBlank()) {
            return null; // 未配置 jupas.business.hirag-endpoint 时静默留空
        }
        try {
            String prompt = String.format(
                    "你是香港 JUPAS 升学顾问。学生目标课程：%s %s (%s)，计分方式：%s，当前加权总分：%s，历年中位数：%s，状态：%s。请用简洁中文给出针对性的追分科目建议与排位策略。",
                    eval.institution(), eval.nameZh(), eval.jupasCode(),
                    eval.calculationMethodName(), eval.weightedTotal(), eval.median(), eval.gapStatus()
            );
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            if (config.getHiragApiKey() != null && !config.getHiragApiKey().isBlank()) {
                headers.setBearerAuth(config.getHiragApiKey());
            }
            HttpEntity<Map<String, Object>> req = new HttpEntity<>(Map.of("query", prompt), headers);
            ResponseEntity<Map> resp = restTemplate.postForEntity(config.getHiragEndpoint(), req, Map.class);
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                Object ans = resp.getBody().getOrDefault("answer", resp.getBody().get("response"));
                return ans != null ? ans.toString() : null;
            }
        } catch (Exception ex) {
            return "HiRAG 暂不可用：" + ex.getMessage();
        }
        return null;
    }
}
