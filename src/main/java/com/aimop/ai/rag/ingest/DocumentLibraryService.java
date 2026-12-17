package com.aimop.ai.rag.ingest;

import com.aimop.ai.rag.model.IngestResult;
import com.aimop.ai.rag.store.VectorStore;
import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

@Slf4j
@Service
public class DocumentLibraryService {

    private final DocumentIngestService documentIngestService;
    private final VectorStore vectorStore;
    private final String docsDir;

    public DocumentLibraryService(
            DocumentIngestService documentIngestService,
            VectorStore vectorStore,
            @Value("${rag.docs-dir}") String docsDir) {
        this.documentIngestService = documentIngestService;
        this.vectorStore = vectorStore;
        this.docsDir = docsDir;
    }

    public IngestResult ingestAll() {
        // 防重复
        if (vectorStore.size() > 0) {
            throw new BizException(ResultCode.PARAM_INVALID, "向量库已有数据，请重启应用后再重建");
        }
        Path absolutePath = Paths.get(docsDir).toAbsolutePath();
        //  判断目录是否存在
        if (!Files.isDirectory(absolutePath)) {
            throw new BizException(ResultCode.PARAM_INVALID, "文档目录不存在:" + absolutePath);
        }
        try (Stream<Path> stream = Files.list(absolutePath)) {
            List<Path> mdList = stream
                    .filter(Files::isRegularFile) // 只保留文件，排除文件夹、软链接目录
                    .filter(p -> p.getFileName().toString().toLowerCase().endsWith(".md"))
                    .sorted() // 按路径自然排序
                    .toList();
            List<IngestResult.DocSummary> docSummaries = new ArrayList<>();
            int chunkCount = 0;
            for (Path path : mdList) {
                //  拿到完整文件名称
                String fileName = path.getFileName().toString();
                //  规定docId为完整文件名去掉'.md'
                String docId = fileName.substring(0, fileName.length() - ".md".length());
                //  读出文件内容
                String content = Files.readString(path, StandardCharsets.UTF_8);
                //  调用批量Embedding服务
                int chunks = documentIngestService.ingestBatch(docId, fileName, content);
                log.info("ingest文件:{} 块数:{}", fileName, chunks);
                docSummaries.add(new IngestResult.DocSummary(docId, fileName, chunks));
                chunkCount += chunks;
            }
            return new IngestResult(docSummaries.size(), chunkCount, vectorStore.size(), docSummaries);
        } catch (IOException e) {
            throw new BizException(ResultCode.SYSTEM_ERROR, "读取文档目录失败:" + e.getMessage());
        }
    }
}
