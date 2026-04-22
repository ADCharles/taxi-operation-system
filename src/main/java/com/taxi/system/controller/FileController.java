package com.taxi.system.controller;

import com.taxi.system.common.Result;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

@RestController
@RequestMapping("/api/file")
public class FileController {

    @PostMapping("/upload")
    public Result<String> upload(MultipartFile file) {
        if (file.isEmpty()) {
            return Result.error("文件不能为空");
        }
        try {
            // 获取项目根目录并在其下创建 uploads 文件夹
            String projectPath = System.getProperty("user.dir");
            File uploadDir = new File(projectPath, "uploads");
            if (!uploadDir.exists()) {
                uploadDir.mkdirs(); // 如果文件夹不存在则创建
            }

            // 生成唯一文件名，防止重名覆盖
            String originalFilename = file.getOriginalFilename();
            String suffix = originalFilename.substring(originalFilename.lastIndexOf("."));
            String newFilename = UUID.randomUUID().toString().replace("-", "") + suffix;

            // 保存文件到本地硬盘
            File dest = new File(uploadDir, newFilename);
            file.transferTo(dest);

            // 返回可以直接在浏览器中访问的相对路径
            String fileUrl = "/uploads/" + newFilename;
            return Result.success(fileUrl);
        } catch (IOException e) {
            e.printStackTrace();
            return Result.error("文件上传失败");
        }
    }
}