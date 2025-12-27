package com.example.controller;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.SecureUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import com.example.common.Result;
import com.example.common.ResultCode;
import com.example.entity.Account;
import com.example.entity.AuthorityInfo;
import com.example.exception.CustomException;
import com.example.entity.AdminInfo;
import com.example.entity.UserInfo;

import com.example.service.AdminInfoService;
import com.example.service.UserInfoService;

import org.springframework.web.bind.annotation.*;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import cn.hutool.json.JSONUtil;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@RestController
public class AccountController {

    @Value("${authority.info}")
    private String authorityStr;

	@Resource
	private AdminInfoService adminInfoService;
	@Resource
	private UserInfoService userInfoService;

    /**
     * 简单登录防爆破：基于用户名 + IP 在内存中记录失败次数和锁定时间
     */
    private static final Map<String, LoginFailInfo> LOGIN_FAIL_CACHE = new ConcurrentHashMap<>();
    /** 在该时间窗口内连续失败超过最大次数将会被短暂锁定（毫秒） */
    private static final long LOGIN_WINDOW_MILLIS = 10 * 60 * 1000L; // 10 分钟
    /** 账号被锁定的持续时间（毫秒） */
    private static final long LOGIN_LOCK_MILLIS = 5 * 60 * 1000L;    // 5 分钟
    /** 短时间内最大允许的失败次数 */
    private static final int MAX_FAIL_TIMES = 5;

    private static class LoginFailInfo {
        private int failCount;
        private long lastFailTime;
        private long lockStartTime;

        public LoginFailInfo() {
        }

        public int getFailCount() {
            return failCount;
        }

        public void setFailCount(int failCount) {
            this.failCount = failCount;
        }

        public long getLastFailTime() {
            return lastFailTime;
        }

        public void setLastFailTime(long lastFailTime) {
            this.lastFailTime = lastFailTime;
        }

        public long getLockStartTime() {
            return lockStartTime;
        }

        public void setLockStartTime(long lockStartTime) {
            this.lockStartTime = lockStartTime;
        }
    }

    /**
     * 生成登录限流 key（用户名 + IP）
     */
    private String buildLoginKey(String username, HttpServletRequest request) {
        String ip = getClientIp(request);
        return username + "@" + ip;
    }

    /**
     * 获取客户端真实 IP
     */
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("x-forwarded-for");
        if (StrUtil.isNotBlank(ip) && !"unknown".equalsIgnoreCase(ip)) {
            int index = ip.indexOf(',');
            if (index > 0) {
                ip = ip.substring(0, index);
            }
            return ip;
        }
        ip = request.getHeader("Proxy-Client-IP");
        if (StrUtil.isNotBlank(ip) && !"unknown".equalsIgnoreCase(ip)) {
            return ip;
        }
        ip = request.getHeader("WL-Proxy-Client-IP");
        if (StrUtil.isNotBlank(ip) && !"unknown".equalsIgnoreCase(ip)) {
            return ip;
        }
        return request.getRemoteAddr();
    }

    /**
     * 登录前校验：判断是否已经被锁定
     */
    private void checkLoginLocked(String username, HttpServletRequest request) {
        String key = buildLoginKey(username, request);
        LoginFailInfo info = LOGIN_FAIL_CACHE.get(key);
        if (info == null) {
            return;
        }
        long now = System.currentTimeMillis();

        // 如果在锁定期内，直接拒绝
        if (info.getLockStartTime() > 0 && now - info.getLockStartTime() < LOGIN_LOCK_MILLIS) {
            long remain = (LOGIN_LOCK_MILLIS - (now - info.getLockStartTime())) / 1000;
            throw new CustomException(ResultCode.USER_ACCOUNT_LOCKED.code,
                    "该账号尝试登录失败次数过多，请 " + remain + " 秒后再试");
        }

        // 锁定期已过，且时间窗口外，清空记录
        if (info.getLockStartTime() > 0 && now - info.getLockStartTime() >= LOGIN_LOCK_MILLIS) {
            LOGIN_FAIL_CACHE.remove(key);
        }
    }

    /**
     * 登录失败记录处理
     */
    private void recordLoginFail(String username, HttpServletRequest request) {
        String key = buildLoginKey(username, request);
        long now = System.currentTimeMillis();
        LOGIN_FAIL_CACHE.compute(key, (k, v) -> {
            if (v == null) {
                v = new LoginFailInfo();
            }
            // 如果距离上次失败已经超过窗口，重置计数
            if (now - v.getLastFailTime() > LOGIN_WINDOW_MILLIS) {
                v.setFailCount(1);
            } else {
                v.setFailCount(v.getFailCount() + 1);
            }
            v.setLastFailTime(now);

            // 超过最大失败次数，开始锁定
            if (v.getFailCount() >= MAX_FAIL_TIMES) {
                v.setLockStartTime(now);
            }
            return v;
        });
    }

    /**
     * 登录成功后清理失败记录
     */
    private void clearLoginFail(String username, HttpServletRequest request) {
        String key = buildLoginKey(username, request);
        LOGIN_FAIL_CACHE.remove(key);
    }


    @PostMapping("/login")
    public Result<Account> login(@RequestBody Account account, HttpServletRequest request) {
        if (StrUtil.isBlank(account.getName()) || StrUtil.isBlank(account.getPassword()) || account.getLevel() == null) {
            throw new CustomException(ResultCode.PARAM_LOST_ERROR);
        }

        // 登录前先检查是否已经被锁定
        checkLoginLocked(account.getName(), request);

        Integer level = account.getLevel();
        Account login = new Account();
        try {
		if (1 == level) {
			login = adminInfoService.login(account.getName(), account.getPassword());
		}
		if (2 == level) {
			login = userInfoService.login(account.getName(), account.getPassword());
            }
        } catch (CustomException e) {
            // 凭证错误等情况，记录失败，增强防暴力破解
            recordLoginFail(account.getName(), request);
            throw e;
		}

        // 登录成功，清理失败记录
        clearLoginFail(account.getName(), request);
        request.getSession().setAttribute("user", login);
        return Result.success(login);
    }

    @PostMapping("/register")
    public Result<Account> register(@RequestBody Account account) {
        Integer level = account.getLevel();
        Account login = new Account();
		if (1 == level) {
			AdminInfo info = new AdminInfo();
			BeanUtils.copyProperties(account, info);
			login = adminInfoService.add(info);
		}
		if (2 == level) {
			UserInfo info = new UserInfo();
			BeanUtils.copyProperties(account, info);
			login = userInfoService.add(info);
		}

        return Result.success(login);
    }

    @GetMapping("/logout")
    public Result logout(HttpServletRequest request) {
        request.getSession().setAttribute("user", null);
        return Result.success();
    }

    @GetMapping("/auth")
    public Result getAuth(HttpServletRequest request) {
        Object user = request.getSession().getAttribute("user");
        if(user == null) {
            return Result.error("401", "未登录");
        }
        return Result.success(user);
    }

    @GetMapping("/getAccountInfo")
    public Result<Object> getAccountInfo(HttpServletRequest request) {
        Account account = (Account) request.getSession().getAttribute("user");
        if (account == null) {
            return Result.success(new Object());
        }
        Integer level = account.getLevel();
		if (1 == level) {
			return Result.success(adminInfoService.findById(account.getId()));
		}
		if (2 == level) {
			return Result.success(userInfoService.findById(account.getId()));
		}

        return Result.success(new Object());
    }

    @GetMapping("/getSession")
    public Result<Map<String, String>> getSession(HttpServletRequest request) {
        Account account = (Account) request.getSession().getAttribute("user");
        if (account == null) {
            return Result.success(new HashMap<>(1));
        }
        Map<String, String> map = new HashMap<>(1);
        map.put("username", account.getName());
        return Result.success(map);
    }

    @GetMapping("/getAuthority")
    public Result<List<AuthorityInfo>> getAuthorityInfo() {
        List<AuthorityInfo> authorityInfoList = JSONUtil.toList(JSONUtil.parseArray(authorityStr), AuthorityInfo.class);
        return Result.success(authorityInfoList);
    }

    /**
    * 获取当前用户所能看到的模块信息
    * @param request
    * @return
    */
    @GetMapping("/authority")
    public Result<List<Integer>> getAuthorityInfo(HttpServletRequest request) {
        Account user = (Account) request.getSession().getAttribute("user");
        if (user == null) {
            return Result.success(new ArrayList<>());
        }
        JSONArray objects = JSONUtil.parseArray(authorityStr);
        for (Object object : objects) {
            JSONObject jsonObject = (JSONObject) object;
            if (user.getLevel().equals(jsonObject.getInt("level"))) {
                JSONArray array = JSONUtil.parseArray(jsonObject.getStr("models"));
                List<Integer> modelIdList = array.stream().map((o -> {
                    JSONObject obj = (JSONObject) o;
                    return obj.getInt("modelId");
                    })).collect(Collectors.toList());
                return Result.success(modelIdList);
            }
        }
        return Result.success(new ArrayList<>());
    }

    @GetMapping("/permission/{modelId}")
    public Result<List<Integer>> getPermission(@PathVariable Integer modelId, HttpServletRequest request) {
        List<AuthorityInfo> authorityInfoList = JSONUtil.toList(JSONUtil.parseArray(authorityStr), AuthorityInfo.class);
        Account user = (Account) request.getSession().getAttribute("user");
        if (user == null) {
            return Result.success(new ArrayList<>());
        }
        Optional<AuthorityInfo> optional = authorityInfoList.stream().filter(x -> x.getLevel().equals(user.getLevel())).findFirst();
        if (optional.isPresent()) {
            Optional<AuthorityInfo.Model> firstOption = optional.get().getModels().stream().filter(x -> x.getModelId().equals(modelId)).findFirst();
            if (firstOption.isPresent()) {
                List<Integer> info = firstOption.get().getOperation();
                return Result.success(info);
            }
        }
        return Result.success(new ArrayList<>());
    }

    @PutMapping("/updatePassword")
    public Result updatePassword(@RequestBody Account info, HttpServletRequest request) {
        Account account = (Account) request.getSession().getAttribute("user");
        if (account == null) {
            return Result.error(ResultCode.USER_NOT_EXIST_ERROR.code, ResultCode.USER_NOT_EXIST_ERROR.msg);
        }
        String oldPassword = SecureUtil.md5(info.getPassword());
        if (!oldPassword.equals(account.getPassword())) {
            return Result.error(ResultCode.PARAM_PASSWORD_ERROR.code, ResultCode.PARAM_PASSWORD_ERROR.msg);
        }
        info.setPassword(SecureUtil.md5(info.getNewPassword()));
        Integer level = account.getLevel();
		if (1 == level) {
			AdminInfo adminInfo = new AdminInfo();
			BeanUtils.copyProperties(info, adminInfo);
			adminInfoService.update(adminInfo);
		}
		if (2 == level) {
			UserInfo userInfo = new UserInfo();
			BeanUtils.copyProperties(info, userInfo);
			userInfoService.update(userInfo);
		}

        info.setLevel(level);
        info.setName(account.getName());
        // 清空session，让用户重新登录
        request.getSession().setAttribute("user", null);
        return Result.success();
    }

    @PostMapping("/resetPassword")
    public Result resetPassword(@RequestBody Account account) {
        Integer level = account.getLevel();
		if (1 == level) {
			AdminInfo info = adminInfoService.findByUserName(account.getName());
			if (info == null) {
				return Result.error(ResultCode.USER_NOT_EXIST_ERROR.code, ResultCode.USER_NOT_EXIST_ERROR.msg);
			}
			info.setPassword(SecureUtil.md5("123456"));
			adminInfoService.update(info);
		}
		if (2 == level) {
			UserInfo info = userInfoService.findByUserName(account.getName());
			if (info == null) {
				return Result.error(ResultCode.USER_NOT_EXIST_ERROR.code, ResultCode.USER_NOT_EXIST_ERROR.msg);
			}
			info.setPassword(SecureUtil.md5("123456"));
			userInfoService.update(info);
		}

        return Result.success();
    }
}
