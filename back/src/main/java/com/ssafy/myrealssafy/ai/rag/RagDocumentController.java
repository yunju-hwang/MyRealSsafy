package com.ssafy.myrealssafy.ai.rag;

import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/ai/documents")
class RagDocumentController {
    private final RagDocumentService documents;

    RagDocumentController(RagDocumentService documents) {
        this.documents = documents;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    ApiResponse<RagDocumentService.Indexed> upload(@RequestParam("title") @NotBlank @Size(max = 150) String title,
                                                    @RequestParam("file") MultipartFile file) {
        return ApiResponse.success("문서 색인 완료", documents.index(title, file));
    }

    @GetMapping
    ApiResponse<List<RagDocumentMapper.Document>> list() {
        return ApiResponse.success("문서 목록 조회 완료", documents.list());
    }

    @DeleteMapping("/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable("documentId") @Positive long id) {
        documents.delete(id);
    }
}
