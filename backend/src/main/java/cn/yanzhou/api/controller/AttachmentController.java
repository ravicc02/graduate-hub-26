package cn.yanzhou.api.controller;

import cn.yanzhou.api.security.SessionAccountResolver;
import cn.yanzhou.application.port.in.*;
import cn.yanzhou.application.dto.AttachmentDownload;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/files")
public class AttachmentController {
  private final AttachmentUseCase attachments;
  private final SessionAccountResolver sessions;

  public AttachmentController(AttachmentUseCase attachments, SessionAccountResolver sessions) {
    this.attachments = attachments;
    this.sessions = sessions;
  }

  @PostMapping
  public Map<String, String> upload(HttpServletRequest request, @RequestParam MultipartFile file)
      throws IOException {
    return Map.of(
        "file",
        attachments.upload(sessions.require(request), file.getOriginalFilename(), file.getBytes()));
  }

  @GetMapping("/{id}/{rid}")
  public ResponseEntity<byte[]> download(
      HttpServletRequest request, @PathVariable String id, @PathVariable long rid) {
    AttachmentDownload file = attachments.download(sessions.require(request), id, rid);
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_OCTET_STREAM)
        .header(
            "Content-Disposition",
            ContentDisposition.attachment()
                .filename(file.filename(), StandardCharsets.UTF_8)
                .build()
                .toString())
        .body(file.bytes());
  }
}
