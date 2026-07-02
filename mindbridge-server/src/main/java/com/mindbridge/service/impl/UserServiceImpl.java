package com.mindbridge.service.impl;

import cn.hutool.captcha.CaptchaUtil;
import cn.hutool.captcha.LineCaptcha;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mindbridge.dto.*;
import com.mindbridge.entity.User;
import com.mindbridge.mapper.UserMapper;
import com.mindbridge.service.UserService;
import com.mindbridge.util.JwtUtil;
import com.mindbridge.util.RedisUtil;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * 用户服务实现类
 * 包含登录、注册、验证码生成与校验等业务逻辑
 */
@Slf4j
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    @Autowired
    private RedisUtil redisUtil;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JavaMailSender mailSender;

    /** 验证码过期时间（分钟） */
    private static final long CAPTCHA_EXPIRE = 5;

    /** 邮箱验证码前缀 */
    private static final String CAPTCHA_PREFIX = "captcha:";

    /** 邮箱验证码前缀 */
    private static final String EMAIL_CODE_PREFIX = "email_code:";

    @Override
    public CaptchaResponse generateCaptcha() {
        // 使用 Hutool 的 LineCaptcha 生成图形验证码（宽150，高40，4位验证码，干扰线数100）
        LineCaptcha lineCaptcha = CaptchaUtil.createLineCaptcha(150, 40, 4, 100);

        // 生成唯一标识 UUID
        String uuid = IdUtil.fastUUID();

        // 获取验证码文本（转为小写，忽略大小写）
        String code = lineCaptcha.getCode().toLowerCase();

        // 将验证码存入 Redis，key = captcha:{uuid}，有效期5分钟
        redisUtil.set(CAPTCHA_PREFIX + uuid, code, CAPTCHA_EXPIRE, TimeUnit.MINUTES);

        log.info("生成图形验证码: uuid={}, code={}", uuid, code);

        // 返回 Base64 图片（不含 data:image/png;base64, 前缀）
        return new CaptchaResponse(uuid, lineCaptcha.getImageBase64());
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        // 1. 校验图形验证码
        String cacheCode = redisUtil.get(CAPTCHA_PREFIX + request.getCaptchaUuid());
        if (StrUtil.isBlank(cacheCode)) {
            throw new RuntimeException("验证码已过期，请刷新重试");
        }
        if (!cacheCode.equals(request.getCaptchaCode().toLowerCase())) {
            throw new RuntimeException("验证码错误");
        }
        // 验证通过后立即删除验证码，防止重复使用
        redisUtil.delete(CAPTCHA_PREFIX + request.getCaptchaUuid());

        // 2. 根据用户名查询用户
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getUsername, request.getUsername());
        User user = this.getOne(wrapper);

        if (user == null) {
            throw new RuntimeException("账号或密码错误");
        }

        // 3. 校验密码（BCrypt）
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new RuntimeException("账号或密码错误");
        }

        // 4. 生成 JWT Token
        String token = jwtUtil.generateToken(user.getUserId(), user.getUsername(), user.getRole());

        log.info("用户登录成功: username={}, role={}", user.getUsername(), user.getRole());

        return new LoginResponse(token, user.getRole(), user.getUsername());
    }

    @Override
    public void register(RegisterRequest request) {
        // 1. 校验邮箱验证码
        String cacheCode = redisUtil.get(EMAIL_CODE_PREFIX + request.getEmail());
        if (StrUtil.isBlank(cacheCode)) {
            throw new RuntimeException("邮箱验证码已过期，请重新获取");
        }
        if (!cacheCode.equals(request.getEmailCode())) {
            throw new RuntimeException("邮箱验证码错误");
        }
        // 验证通过后立即删除
        redisUtil.delete(EMAIL_CODE_PREFIX + request.getEmail());

        // 2. 检查用户名是否已存在
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getUsername, request.getUsername());
        if (this.count(wrapper) > 0) {
            throw new RuntimeException("用户名已被注册");
        }

        // 3. 检查邮箱是否已被使用
        wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getEmail, request.getEmail());
        if (this.count(wrapper) > 0) {
            throw new RuntimeException("邮箱已被注册");
        }

        // 4. 创建用户（密码使用 BCrypt 加密）
        User user = new User();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setPhone(request.getPhone());
        user.setEmail(request.getEmail());
        user.setRole("user");

        this.save(user);

        log.info("用户注册成功: username={}, email={}", user.getUsername(), user.getEmail());
    }

    @Override
    public void sendEmailCode(String email) {
        // 1. 检查是否频繁发送（防止刷接口）
        String cacheCode = redisUtil.get(EMAIL_CODE_PREFIX + email);
        if (StrUtil.isNotBlank(cacheCode)) {
            // 如果已有未过期的验证码，提示稍后再试
            throw new RuntimeException("验证码已发送，请稍后再试");
        }

        // 2. 生成6位随机数字验证码
        String code = String.format("%06d", (int) (Math.random() * 1000000));

        // 3. 将验证码存入 Redis，key = email_code:{email}，有效期5分钟
        redisUtil.set(EMAIL_CODE_PREFIX + email, code, CAPTCHA_EXPIRE, TimeUnit.MINUTES);

        // 4. 发送邮件
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom("1219825857@qq.com");
            helper.setTo(email);
            helper.setSubject("MindBridge 心理疏导系统 - 邮箱验证码");

            // HTML 格式邮件内容
            String html = "<div style=\"max-width:600px;margin:0 auto;padding:20px;background:#f5f9ff;border-radius:8px;\">"
                    + "<h2 style=\"color:#6C9BCF;text-align:center;\">MindBridge 心理疏导系统</h2>"
                    + "<hr style=\"border:1px solid #e0e8f0;\">"
                    + "<p style=\"font-size:14px;color:#555;\">您好！</p>"
                    + "<p style=\"font-size:14px;color:#555;\">您的注册验证码为：</p>"
                    + "<div style=\"text-align:center;padding:15px;margin:15px 0;background:#fff;border-radius:4px;\">"
                    + "<span style=\"font-size:32px;font-weight:bold;color:#6C9BCF;letter-spacing:8px;\">" + code + "</span></div>"
                    + "<p style=\"font-size:12px;color:#999;text-align:center;\">验证码5分钟内有效，请勿泄露给他人。</p>"
                    + "<p style=\"font-size:12px;color:#999;text-align:center;\">—— 每一次倾诉，都值得被聆听 ——</p>"
                    + "</div>";
            helper.setText(html, true);

            mailSender.send(message);
            log.info("发送邮箱验证码成功: email={}, code={}", email, code);
        } catch (MessagingException e) {
            // 发送失败时删除 Redis 中的验证码
            redisUtil.delete(EMAIL_CODE_PREFIX + email);
            log.error("发送邮箱验证码失败: email={}", email, e);
            throw new RuntimeException("验证码发送失败，请稍后重试");
        }
    }
}
