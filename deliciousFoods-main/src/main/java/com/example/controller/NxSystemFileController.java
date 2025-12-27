package com.example.controller;

import cn.hutool.core.io.FileUtil;
import com.example.common.Result;
import com.example.entity.NxSystemFileInfo;
import com.example.exception.CustomException;
import com.example.service.NxSystemFileInfoService;
import com.github.pagehelper.PageInfo;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/files")
public class NxSystemFileController {

    private static final String BASE_PATH = System.getProperty("user.dir") + "/src/main/resources/static/file/";
    /** 最大单文件大小（字节）-- 10 MB */
    private static final long MAX_FILE_SIZE = 10L * 1024L * 1024L;
    /** 通用允许的扩展名（小写，无点） */
    private static final Set<String> ALLOWED_EXTENSIONS = new HashSet<>(Arrays.asList("png","jpg","jpeg","gif","webp","mp4","pdf"));
    /** 仅图片允许的扩展名 */
    private static final Set<String> IMAGE_EXTENSIONS = new HashSet<>(Arrays.asList("png","jpg","jpeg","gif","webp"));

    @Resource
    private NxSystemFileInfoService nxSystemFileInfoService;

    @PostMapping("/upload")
    public Result<NxSystemFileInfo> upload(MultipartFile file, HttpServletRequest request) throws IOException {
        if (file == null || file.isEmpty()) {
            return Result.error("4001", "文件为空");
        }

        // 文件大小校验
        if (file.getSize() > MAX_FILE_SIZE) {
            return Result.error("4002", "文件过大，最大支持 " + (MAX_FILE_SIZE / 1024 / 1024) + " MB");
        }

        String originName = file.getOriginalFilename();
        String ext = FileUtil.extName(originName).toLowerCase();
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            return Result.error("4003", "不支持的文件类型：" + ext);
        }

        // 简单校验 contentType（双重校验，不能完全依赖，但可提高难度）
        String contentType = file.getContentType();
        if (IMAGE_EXTENSIONS.contains(ext)) {
            if (contentType == null || !contentType.toLowerCase().startsWith("image")) {
                return Result.error("4004", "请上传有效的图片文件");
            }
        } else if ("mp4".equals(ext)) {
            if (contentType == null || !contentType.toLowerCase().startsWith("video")) {
                return Result.error("4005", "请上传有效的视频文件");
            }
        } else if ("pdf".equals(ext)) {
            if (contentType == null || !contentType.toLowerCase().contains("pdf")) {
                return Result.error("4006", "请上传有效的 PDF 文件");
            }
        }

        // 文件名加个时间戳（保留原始扩展名）
        FileUtil.mkdir(BASE_PATH);
        String fileName = FileUtil.mainName(originName) + System.currentTimeMillis() + "." + ext;

        // 2. 文件上传
        FileUtil.writeBytes(file.getBytes(), BASE_PATH + fileName);

        // 3. 信息入库，获取文件id
        NxSystemFileInfo info = new NxSystemFileInfo();
        info.setOriginName(originName);
        info.setFileName(fileName);
        NxSystemFileInfo addInfo = nxSystemFileInfoService.add(info);
        if (addInfo != null) {
            return Result.success(addInfo);
        } else {
            return Result.error("4001", "上传失败");
        }
    }

    @PostMapping("/notice/upload")
    public Result<Map<String, String>> noticeUpload(MultipartFile file, HttpServletRequest request) throws IOException {
        if (file == null || file.isEmpty()) {
            return Result.error("4001", "文件为空");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            return Result.error("4002", "文件过大，最大支持 " + (MAX_FILE_SIZE / 1024 / 1024) + " MB");
        }

        String originName = file.getOriginalFilename();
        String ext = FileUtil.extName(originName).toLowerCase();
        if (!IMAGE_EXTENSIONS.contains(ext)) {
            return Result.error("4003", "只支持图片上传");
        }

        String contentType = file.getContentType();
        if (contentType == null || !contentType.toLowerCase().startsWith("image")) {
            return Result.error("4004", "请上传有效的图片文件");
        }

        // 文件名加个时间戳
        String fileName = FileUtil.mainName(originName) + System.currentTimeMillis() + "." + ext;
        // 2. 缩小尺寸
        FileUtil.mkdir(BASE_PATH);
        Thumbnails.of(file.getInputStream()).width(400).toFile(BASE_PATH + fileName);

        // 3. 信息入库，获取文件id
        NxSystemFileInfo info = new NxSystemFileInfo();
        info.setOriginName(originName);
        info.setFileName(fileName);
        NxSystemFileInfo addInfo = nxSystemFileInfoService.add(info);

        Map<String, String> map = new HashMap<>(2);
        map.put("src", "/files/download/" + addInfo.getId());
        map.put("title", originName);
        return Result.success(map);
    }

    @GetMapping("/page/{name}")
    public Result<PageInfo<NxSystemFileInfo>> filePage(@PathVariable String name,
                                                       @RequestParam(defaultValue = "1") Integer pageNum,
                                                       @RequestParam(defaultValue = "10") Integer pageSize) {

        PageInfo<NxSystemFileInfo> pageInfo = nxSystemFileInfoService.findPage(name, pageNum, pageSize);
        return Result.success(pageInfo);
    }

    @GetMapping("/download/{id}")
    public void download(@PathVariable String id, HttpServletResponse response) throws IOException {
        if ("null".equals(id)) {
            throw new CustomException("1001", "您未上传文件");
        }
        NxSystemFileInfo nxSystemFileInfo = nxSystemFileInfoService.findById(Long.parseLong(id));
        if (nxSystemFileInfo == null) {
            throw new CustomException("1001", "未查询到该文件");
        }
        byte[] bytes = FileUtil.readBytes(BASE_PATH + nxSystemFileInfo.getFileName());
        response.reset();
        // 设置response的Header
        response.addHeader("Content-Disposition", "attachment;filename=" + URLEncoder.encode(nxSystemFileInfo.getOriginName(), "UTF-8"));
        response.addHeader("Content-Length", "" + bytes.length);
        OutputStream toClient = new BufferedOutputStream(response.getOutputStream());
        response.setContentType("application/octet-stream");
        toClient.write(bytes);
        toClient.flush();
        toClient.close();
    }

    @DeleteMapping("/{id}")
    public Result deleteFile(@PathVariable String id) {
        NxSystemFileInfo nxSystemFileInfo = nxSystemFileInfoService.findById(Long.parseLong(id));
        if (nxSystemFileInfo == null) {
            throw new CustomException("1001", "未查询到该文件");
        }
        String name = nxSystemFileInfo.getFileName();
        // 先删除文件
        FileUtil.del(new File(BASE_PATH + name));
        // 再删除表记录
        nxSystemFileInfoService.delete(Long.parseLong(id));

        return Result.success();
    }

    @GetMapping("/{id}")
    public Result<NxSystemFileInfo> getById(@PathVariable String id) {
        NxSystemFileInfo nxSystemFileInfo = nxSystemFileInfoService.findById(Long.parseLong(id));
        if (nxSystemFileInfo == null) {
            throw new CustomException("1001", "数据库未查到此文件");
        }
        try {
            FileUtil.readBytes(BASE_PATH + nxSystemFileInfo.getFileName());
        } catch (Exception e) {
            throw new CustomException("1001", "此文件已被您删除");
        }
        return Result.success(nxSystemFileInfo);
    }
}
