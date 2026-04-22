package com.taxi.system.controller;

import com.taxi.system.common.Result;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

@RestController
@RequestMapping("/api/file")
public class FileController {

    @PostMapping("/upload")
    public Result<String> upload(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return Result.error("文件不能为空");
        }
        try {
            String projectPath = System.getProperty("user.dir");
            File uploadDir = new File(projectPath, "uploads");
            if (!uploadDir.exists()) {
                uploadDir.mkdirs();
            }

            String originalFilename = file.getOriginalFilename();
            String suffix = originalFilename != null ? originalFilename.substring(originalFilename.lastIndexOf(".")) : ".jpg";
            String newFilename = UUID.randomUUID().toString().replace("-", "") + suffix;

            File dest = new File(uploadDir, newFilename);
            file.transferTo(dest);

            String fileUrl = "/uploads/" + newFilename;

            // 手动构建 Result，明确把 fileUrl 放入 Data 中，防止被识别为 message
            Result<String> result = new Result<>();
            result.setCode(200);
            result.setMessage("上传成功");
            result.setData(fileUrl);
            return result;

        } catch (IOException e) {
            e.printStackTrace();
            return Result.error("文件上传失败");
        }
    }
}