package com.aimop.ai.controller;

import com.aimop.ai.rag.ask.RagAskService;
import com.aimop.ai.rag.eval.EvalReport;
import com.aimop.ai.rag.eval.RagEvalService;
import com.aimop.ai.rag.ingest.DocumentLibraryService;
import com.aimop.ai.rag.model.IngestResult;
import com.aimop.ai.rag.model.RagAskRequest;
import com.aimop.ai.rag.model.RagAskResponse;
import com.aimop.common.result.Result;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rag")
public class RagController {

    @Resource
    private RagAskService ragAskService;
    @Resource
    private DocumentLibraryService documentLibraryService;
    @Resource
    private RagEvalService ragEvalService;

    @PostMapping("/ask")
    public Result<RagAskResponse> ask(@RequestBody RagAskRequest request) {
        return Result.success(ragAskService.ask(request));
    }

    @PostMapping("/ingestAll")
    public Result<IngestResult> ingestAll() {
        return Result.success(documentLibraryService.ingestAll());
    }

    @PostMapping("/eval")
    public Result<EvalReport> eval() {
        return Result.success(ragEvalService.run());
    }
}
