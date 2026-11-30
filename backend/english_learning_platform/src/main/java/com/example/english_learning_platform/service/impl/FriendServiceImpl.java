package com.example.english_learning_platform.service.impl;

import com.example.english_learning_platform.dto.FriendRankingDTO;
import com.example.english_learning_platform.dto.UnreadCountDTO;
import com.example.english_learning_platform.entity.*;
import com.example.english_learning_platform.repository.*;
import com.example.english_learning_platform.service.FriendService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class FriendServiceImpl implements FriendService {

    private static final Logger logger = LoggerFactory.getLogger(FriendServiceImpl.class);

    private final UserRepository userRepository;
    private final FriendRepository friendRepository;
    private final FriendRequestRepository friendRequestRepository;
    private final MessageRepository messageRepository;
    private final JdbcTemplate jdbcTemplate;

    public FriendServiceImpl(UserRepository userRepository,
                             FriendRepository friendRepository,
                             FriendRequestRepository friendRequestRepository,
                             MessageRepository messageRepository,
                             JdbcTemplate jdbcTemplate) {
        this.userRepository = userRepository;
        this.friendRepository = friendRepository;
        this.friendRequestRepository = friendRequestRepository;
        this.messageRepository = messageRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<User> searchNewFriends(String keyword, Long currentUserId) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return Collections.emptyList();
        }

        // 先查出所有符合关键词的用户 (包含自己和好友)
        List<User> allMatches = userRepository.findByUserNameContainingOrUserEmailContaining(keyword, keyword);

        // 查出当前用户的所有好友 ID（支持双向关系）
        Set<Long> myFriendIds = new HashSet<>();
        List<Long> friendIdsFromRepo = friendRepository.findAllFriendIdsByUserId(currentUserId);
        if (friendIdsFromRepo != null) {
            myFriendIds.addAll(friendIdsFromRepo);
        }

        // 在内存中过滤
        return allMatches.stream()
                // 排除自己 (比较 userId)
                .filter(user -> !user.getUserId().equals(currentUserId))
                // 排除已存在的好友
                .filter(user -> !myFriendIds.contains(user.getUserId()))
                // 限制返回数量 (例如只返回前 20 个)
                .limit(20)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public FriendRequest sendFriendRequest(Long senderId, Long receiverId) {
        // 防止自己给自己发送请求
        if (senderId.equals(receiverId)) {
            throw new RuntimeException("不能给自己发送好友请求");
        }

        // 检查是否已经是好友
        if (friendRepository.existsByUserIdAndFriendId(senderId, receiverId) ||
                friendRepository.existsByUserIdAndFriendId(receiverId, senderId)) {
            throw new RuntimeException("已经是好友关系");
        }

        // 检查是否已发送过请求
        if (friendRequestRepository.existsBySenderIdAndReceiverIdAndStatus(senderId, receiverId, "pending")) {
            throw new RuntimeException("已发送过好友请求");
        }

        FriendRequest request = new FriendRequest();
        request.setSenderId(senderId);
        request.setReceiverId(receiverId);
        request.setStatus("pending");

        return friendRequestRepository.save(request);
    }

    @Override
    public List<Map<String, Object>> getFriendRequests(Long userId) {
        // 查询待处理的好友请求
        List<FriendRequest> requests = friendRequestRepository.findByReceiverIdAndStatus(userId, "pending");
        if (requests == null || requests.isEmpty()) {
            return Collections.emptyList();
        }

        // 收集所有发送者ID，批量查询用户信息，避免 N+1
        Set<Long> senderIds = new HashSet<>();
        for (FriendRequest req : requests) {
            senderIds.add(req.getSenderId());
        }

        List<User> senders = userRepository.findAllById(new ArrayList<>(senderIds));
        Map<Long, User> senderMap = senders.stream().collect(Collectors.toMap(User::getUserId, u -> u));

        List<Map<String, Object>> result = new ArrayList<>();
        for (FriendRequest req : requests) {
            Map<String, Object> item = new HashMap<>();
            item.put("requestId", req.getRequestId());
            item.put("senderId", req.getSenderId());
            item.put("receiverId", req.getReceiverId());
            item.put("status", req.getStatus());
            item.put("createdAt", req.getCreatedAt());

            User sender = senderMap.get(req.getSenderId());
            if (sender != null) {
                item.put("userName", sender.getUserName());
                item.put("avatar", sender.getAvatar());
                item.put("signature", sender.getSignature());
            } else {
                item.put("userName", null);
                item.put("avatar", null);
                item.put("signature", null);
            }

            result.add(item);
        }

        return result;
    }

    @Override
    @Transactional
    public void acceptFriendRequest(Long requestId, Long userId) {
        FriendRequest request = friendRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("好友请求不存在"));

        if (!request.getReceiverId().equals(userId)) {
            throw new RuntimeException("无权限操作");
        }

        // 建立正向关系：申请人 -> 我（若不存在）
        try {
            if (!friendRepository.existsByUserIdAndFriendId(request.getSenderId(), request.getReceiverId())) {
                Friend forwardShip = new Friend();
                forwardShip.setUserId(request.getSenderId());
                forwardShip.setFriendId(request.getReceiverId());
                friendRepository.save(forwardShip);
            }
        } catch (DataIntegrityViolationException e) {
            // 并发场景下可能出现唯一约束冲突，记录并继续
            logger.warn("忽略正向好友插入的唯一约束冲突: {} -> {}", request.getSenderId(), request.getReceiverId());
        }

        // 建立反向关系：我 -> 申请人（若不存在）
        try {
            if (!friendRepository.existsByUserIdAndFriendId(request.getReceiverId(), request.getSenderId())) {
                Friend backwardShip = new Friend();
                backwardShip.setUserId(request.getReceiverId());
                backwardShip.setFriendId(request.getSenderId());
                friendRepository.save(backwardShip);
            }
        } catch (DataIntegrityViolationException e) {
            logger.warn("忽略反向好友插入的唯一约束冲突: {} -> {}", request.getReceiverId(), request.getSenderId());
        }

        // 更新请求状态
        request.setStatus("accepted");
        friendRequestRepository.save(request);
    }

    @Override
    @Transactional
    public void rejectFriendRequest(Long requestId, Long userId) {
        FriendRequest request = friendRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("好友请求不存在"));

        if (!request.getReceiverId().equals(userId)) {
            throw new RuntimeException("无权限操作");
        }

        request.setStatus("rejected");
        friendRequestRepository.save(request);
    }

    @Override
    public List<Map<String, Object>> getFriendList(Long userId) {
        // 支持双向好友关系：使用 findAllFriendIdsByUserId
        List<Long> friendIds = friendRepository.findAllFriendIdsByUserId(userId);
        // 使用公共去重/过滤方法
        List<Long> uniqueFriendIds = dedupeAndFilterFriendIds(userId, friendIds);
        if (uniqueFriendIds.isEmpty()) {
            return Collections.emptyList();
        }

        // 批量查询用户，避免 N+1
        List<User> users = userRepository.findAllById(uniqueFriendIds);
        Map<Long, User> userMap = users.stream()
                .collect(Collectors.toMap(User::getUserId, u -> u));

        List<Map<String, Object>> result = new ArrayList<>();
        for (Long fid : uniqueFriendIds) {
            User friend = userMap.get(fid);
            if (friend == null) continue;
            Map<String, Object> friendInfo = new HashMap<>();
            friendInfo.put("userId", friend.getUserId());
            friendInfo.put("userName", friend.getUserName());
            friendInfo.put("avatar", friend.getAvatar());
            friendInfo.put("userStatus", friend.getUserStatus());
            friendInfo.put("signature", friend.getSignature());
            result.add(friendInfo);
        }

        return result;
    }

    @Override
    @Transactional
    public Message sendMessage(Long senderId, Long receiverId, String content) {
        Message message = new Message();
        message.setSenderId(senderId);
        message.setReceiverId(receiverId);
        message.setContent(content);
        message.setIfRead(false);

        return messageRepository.save(message);
    }

    @Override
    public List<Message> getMessageList(Long userId, Long friendId) {
        return messageRepository.findConversation(userId, friendId);
    }

    @Override
    public Long getUnreadCount(Long userId) {
        return messageRepository.countByReceiverIdAndIfRead(userId, false);
    }

    @Override
    public List<UnreadCountDTO> getUnreadCountGroupByFriend(Long userId) {
        return messageRepository.countUnreadByReceiverIdGroupBySenderId(userId);
    }

    @Override
    @Transactional
    public void markMessagesAsRead(Long receiverId, Long senderId) {
        // 更新该用户（接收者）收到的、来自某个好友（发送者）的所有未读消息为已读
        messageRepository.updateIfReadByReceiverIdAndSenderId(receiverId, senderId, true);
    }

    @Override
    public List<FriendRankingDTO> getFriendWeeklyRanking(Long currentUserId) {
        // 1. 计算本周时间范围：周一00:00 至 周日23:59:59
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime monday = now.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
                .withHour(0).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime sunday = now.with(TemporalAdjusters.nextOrSame(java.time.DayOfWeek.SUNDAY))
                .withHour(23).withMinute(59).withSecond(59).withNano(999999999);

        // 2. 获取当前用户的所有好友（支持双向关系）
        List<Long> friendIds = friendRepository.findAllFriendIdsByUserId(currentUserId);
        // 使用公共去重/过滤方法
        List<Long> uniqueFriendIds = dedupeAndFilterFriendIds(currentUserId, friendIds);
        // 将当前用户也加入排名（用户自己也可参与排行榜）
        if (uniqueFriendIds == null || uniqueFriendIds.isEmpty()) {
            uniqueFriendIds = new ArrayList<>();
            uniqueFriendIds.add(currentUserId);
        } else if (!uniqueFriendIds.contains(currentUserId)) {
            // 保持当前好友顺序的同时把自己放到首位，确保在结果中可见
            uniqueFriendIds.add(0, currentUserId);
        }
        if (uniqueFriendIds.isEmpty()) {
            return new ArrayList<>(); // 无好友返回空列表
        }

        // 批量获取好友用户信息，避免 N+1
        List<User> friendUsers = userRepository.findAllById(uniqueFriendIds);
        Map<Long, User> friendUserMap = friendUsers.stream()
                .collect(Collectors.toMap(User::getUserId, u -> u));

        // 3. 批量统计每个好友的本周去重单词数，避免对每个好友单独查询
        // 【跨模块改动标记·单词打卡服务重建】旧实现走 UserWordProgressRepository
        // .countDistinctWordsByUserIdsAndTimeRange（旧表/实体/仓库已整体移除）。
        // 新口径按 schema.sql：user_word_progress.last_reviewed_at（最近复习时间，即
        // 「好友周排行恢复口径」，走索引 idx_progress_reviewed）落在本周窗口内的
        // DISTINCT word_id，而不是 passed_at。新 mapper（UserWordProgressMapper）目前只提供
        // 写操作，尚无该批量统计查询，此处先用 JdbcTemplate 直查恢复统计口径；
        // 建议后续把该 SQL 下沉为 mapper 的 @Select 方法后替换此处实现。
        Map<Long, Integer> countMap = new HashMap<>();
        String placeholders = uniqueFriendIds.stream()
                .map(id -> "?")
                .collect(Collectors.joining(","));
        List<Object> queryArgs = new ArrayList<>(uniqueFriendIds.size() + 2);
        queryArgs.addAll(uniqueFriendIds);
        queryArgs.add(monday);
        queryArgs.add(sunday);
        List<Map<String, Object>> counts = jdbcTemplate.queryForList(
                "SELECT user_id, COUNT(DISTINCT word_id) AS cnt FROM user_word_progress " +
                        "WHERE user_id IN (" + placeholders + ") " +
                        "AND last_reviewed_at BETWEEN ? AND ? " +
                        "GROUP BY user_id",
                queryArgs.toArray());
        if (counts != null) {
            for (Map<String, Object> row : counts) {
                Object idObj = row.get("user_id");
                Object cntObj = row.get("cnt");
                if (idObj == null) continue;
                Long uid = ((Number) idObj).longValue();
                Integer cnt = cntObj instanceof Number ? ((Number) cntObj).intValue() : 0;
                countMap.put(uid, cnt);
            }
        }

        // 4. 遍历去重后的好友，使用 countMap 填充统计数据
        List<FriendRankingDTO> rankingList = new ArrayList<>();
        for (Long friendId : uniqueFriendIds) {
            User friendUser = friendUserMap.get(friendId);
            if (friendUser == null) continue; // 好友不存在则跳过
            Integer totalWords = countMap.getOrDefault(friendId, 0);
            FriendRankingDTO dto = new FriendRankingDTO();
            dto.setUserId(friendId);
            dto.setAvatar(friendUser.getAvatar());
            dto.setUsername(friendUser.getUserName());
            dto.setTotalWords(totalWords);
            rankingList.add(dto);
        }

        // 额外防护：再次按 userId 去重（并保留 totalWords 较大的那一项），以防意外重复
        Map<Long, FriendRankingDTO> dedupMap = new LinkedHashMap<>();
        for (FriendRankingDTO dto : rankingList) {
            Long uid = dto.getUserId();
            if (uid == null) continue;
            if (!dedupMap.containsKey(uid)) {
                dedupMap.put(uid, dto);
            } else {
                FriendRankingDTO existing = dedupMap.get(uid);
                if (dto.getTotalWords() != null && existing.getTotalWords() != null) {
                    if (dto.getTotalWords() > existing.getTotalWords()) {
                        dedupMap.put(uid, dto);
                    }
                }
            }
        }

        List<FriendRankingDTO> finalList = new ArrayList<>(dedupMap.values());

        // 5. 排序：按单词数降序，数量相同则按用户名升序
        finalList.sort((a, b) -> {
            if (b.getTotalWords().equals(a.getTotalWords())) {
                return a.getUsername().compareTo(b.getUsername());
            }
            return b.getTotalWords().compareTo(a.getTotalWords());
        });

        return finalList;
    }

    // 私有工具方法，仅实现类内部使用，不暴露到接口
    private List<Long> dedupeAndFilterFriendIds(Long selfUserId, List<Long> friendIds) {
        if (friendIds == null || friendIds.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> unique = new LinkedHashSet<>();
        for (Long id : friendIds) {
            if (id != null && !id.equals(selfUserId)) {
                unique.add(id);
            }
        }
        return new ArrayList<>(unique);
    }

    @Transactional
    @Override
    public void deleteFriend(Long userId, Long friendId) {

        // 判断是否是好友
        if (!friendRepository.existsByUserIdAndFriendId(userId, friendId)
                && !friendRepository.existsByUserIdAndFriendId(friendId, userId)) {
            throw new RuntimeException("好友不存在");
        }

        // 删除 user -> friend
        friendRepository.deleteByUserIdAndFriendId(userId, friendId);

        // 删除 friend -> user
        friendRepository.deleteByUserIdAndFriendId(friendId, userId);
    }
}
