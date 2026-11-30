-- ============================================================================
-- english_learning 最终建表脚本（27 张表）
-- ----------------------------------------------------------------------------
-- 设计依据：
--   1. 《单词打卡服务_新数据库整体设计.md》§1.2（20 张原表线上实测 DDL）+ §2.3 微调
--   2. 《建议》最终修订（本脚本的权威依据，逐条落实如下）：
--      问题一：word_senses 用 definition_hash（完整释义 SHA-256）做唯一键依据，
--              part_of_speech 改为 NOT NULL DEFAULT ''（杜绝 NULL 逃逸唯一键）
--      问题二：words 建 (word_id,type_id) 联合唯一键，user_word_progress /
--              checkin_records 用 (word_id,type_id) 复合外键保证词-库一致
--      问题三：删除 reviewed 冗余列，保留 review_count / last_reviewed_at
--      问题四：checkin_records 增加 event_type ENUM('learn','review','practice')
--              与 (user,word,event,date) 唯一约束，避免重复计数
--      问题五：passed/passed_date 合并为单一 passed_at（NULL=未打卡）
--      问题六：统一外键策略（users/courses/ai_chat_sessions/exam_papers 等父子关系
--              全部建外键并明确 ON DELETE CASCADE；仅 user_vocabulary.word_id
--              不建外键——允许记录词库外单词）
--      问题七：27 张表 = 单词打卡 7 张 + 其他模块 20 张（含旧题库遗留/生词本/AI 对话）
--   3. 《单词打卡服务_数据库改动方案.md》§5（数据迁移边界）
-- ----------------------------------------------------------------------------
-- 数据策略：单词打卡 7 表【空数据】；其他模块 20 表回灌原库数据
--          （同目录 other_modules_data.sql，2026-11-11 从旧库提取）
-- 重建方式：原位重建 english_learning —— 2026-11-11 用户决策：旧库单词打卡相关测试数据
--          全部抛弃、其余模块保留原数据。词库原始数据源见项目根目录
--          单词数据集/（cet4/cet6/oxford3000/toefl_ielts CSV，未来词库导入从 CSV 重建）。
-- 执行三步（脚本自带建库语句，不依赖调用方式）：
--   mysql -uroot -p -e "DROP DATABASE IF EXISTS english_learning;"
--   mysql -uroot -p --default-character-set=utf8mb4 < schema.sql
--   mysql -uroot -p --default-character-set=utf8mb4 english_learning < other_modules_data.sql
-- 导入资产统一位置：src/main/resources/（schema.sql / other_modules_data.sql / questionbank_dataimport.sql）
-- ============================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- 建库（可独立执行；重复执行幂等）
CREATE DATABASE IF NOT EXISTS `english_learning` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `english_learning`;

-- 先删除 Hibernate/JPA 自动创建的表（可能有不同列类型，需先清理避免 FK 冲突）
DROP TABLE IF EXISTS `ai_chat_messages`;
DROP TABLE IF EXISTS `ai_chat_sessions`;
DROP TABLE IF EXISTS `question_sub_items`;
DROP TABLE IF EXISTS `exam_papers`;
DROP TABLE IF EXISTS `user_exam_records`;
DROP TABLE IF EXISTS `user_favorites`;
DROP TABLE IF EXISTS `user_settings`;

-- ============================================================================
-- 第〇部分 · 认证/用户（置于最前：单词模块外键依赖 users，
--           保证即使 FK 检查开启时本脚本也能按序执行）
-- ============================================================================
DROP TABLE IF EXISTS `users`;
CREATE TABLE `users` (
  `user_id` bigint NOT NULL AUTO_INCREMENT,
  `user_name` varchar(255) NOT NULL,
  `user_password` varchar(255) NOT NULL,
  `user_email` varchar(255) NOT NULL,
  `avatar` varchar(255) DEFAULT 'https://picsum.photos/seed/default/100/100',
  `user_status` varchar(255) DEFAULT '沉迷学习',
  `signature` varchar(255) DEFAULT '这个人很懒，什么都没写',
  `streak` int DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================================
-- 第一部分 · 单词打卡模块（7 张表，全新设计，空数据）
-- ============================================================================

-- 1) 词汇类型
DROP TABLE IF EXISTS `word_types`;
CREATE TABLE `word_types` (
  `type_id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(50) NOT NULL COMMENT '基础词汇/四级词汇/六级词汇/托福雅思词汇',
  `description` varchar(500) DEFAULT NULL,
  `total_words` bigint NOT NULL DEFAULT 0 COMMENT '该词库拼写级单词数(=words 表该 type_id 行数)，导入时刷新',
  `color` varchar(20) DEFAULT NULL COMMENT '前端词库卡片主题色（emerald/blue/purple/orange）；NULL 时前端用中性默认',
  `icon` varchar(50) DEFAULT NULL COMMENT '前端词库卡片图标（FontAwesome class 如 fa-leaf）；NULL 时前端用中性默认',
  PRIMARY KEY (`type_id`),
  UNIQUE KEY `uk_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2) 单词（词库内拼写级一行；word_normalized 生成列 = LOWER(TRIM(word)) 去重口径）
DROP TABLE IF EXISTS `words`;
CREATE TABLE `words` (
  `word_id` bigint NOT NULL AUTO_INCREMENT,
  `word` varchar(80) NOT NULL COMMENT '拼写原文（保留大小写/空格，展示用）',
  `word_normalized` varchar(80) GENERATED ALWAYS AS (LOWER(TRIM(`word`))) STORED COMMENT '归一化拼写（大小写/首尾空格不敏感的去重口径）',
  `type_id` bigint NOT NULL,
  `image_url` varchar(500) DEFAULT NULL COMMENT '练习三(看图选词)配图',
  `sort_order` int NOT NULL DEFAULT 0,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`word_id`),
  UNIQUE KEY `uk_word_type` (`word_id`,`type_id`) COMMENT '复合外键引用目标（问题二）',
  UNIQUE KEY `uk_type_word_norm` (`type_id`,`word_normalized`) COMMENT '词库内拼写去重',
  CONSTRAINT `fk_words_type` FOREIGN KEY (`type_id`) REFERENCES `word_types` (`type_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3) 单词义项（音标/同反义词/用法/发音归义项层；definition_hash=完整释义 SHA-256）
DROP TABLE IF EXISTS `word_senses`;
CREATE TABLE `word_senses` (
  `sense_id` bigint NOT NULL AUTO_INCREMENT,
  `word_id` bigint NOT NULL,
  `part_of_speech` varchar(20) NOT NULL DEFAULT '' COMMENT '词性；未知用空串（非空保证唯一键有效，问题一）',
  `phonetic` varchar(100) DEFAULT NULL COMMENT '音标（不同词性发音可能不同，故放义项层）',
  `definition` text NOT NULL,
  `definition_hash` char(64) CHARACTER SET ascii COLLATE ascii_bin GENERATED ALWAYS AS (SHA2(`definition`, 256)) STORED COMMENT '完整释义 SHA-256（不截断去重，问题一）',
  `example` text,
  `synonyms` text,
  `antonyms` text,
  `usage_notes` text,
  `audio_url` varchar(500) DEFAULT NULL,
  `sort_order` int NOT NULL DEFAULT 0,
  PRIMARY KEY (`sense_id`),
  UNIQUE KEY `uk_word_pos_defhash` (`word_id`,`part_of_speech`,`definition_hash`),
  CONSTRAINT `fk_senses_word` FOREIGN KEY (`word_id`) REFERENCES `words` (`word_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4) 用户单词进度（当前状态表；passed_at 单字段判据；type_id 冗余+复合外键）
--    word 复合外键无 ON DELETE（RESTRICT）：防误删仍有进度记录的单词（删词前先清进度，有意为之）
DROP TABLE IF EXISTS `user_word_progress`;
CREATE TABLE `user_word_progress` (
  `progress_id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `word_id` bigint NOT NULL,
  `type_id` bigint NOT NULL COMMENT '冗余词库ID，按词库统计走索引；与 word_id 一致由复合外键保证',
  `passed_at` datetime(6) DEFAULT NULL COMMENT '首次打卡时间；NULL=未打卡（替代旧 passed/passed_date 双判据，问题五）',
  `review_count` int NOT NULL DEFAULT 0 COMMENT '复习次数（复习轮次派生用；>0 即复习过，不设 reviewed 列，问题三）',
  `last_reviewed_at` datetime(6) DEFAULT NULL COMMENT '最近复习时间（好友周排行恢复口径）',
  `practice_count` int NOT NULL DEFAULT 0,
  `last_practiced_at` datetime(6) DEFAULT NULL,
  `starred` tinyint(1) NOT NULL DEFAULT 0 COMMENT '收藏（替代 localStorage wordStarred）',
  `starred_at` datetime(6) DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`progress_id`),
  UNIQUE KEY `uk_user_word` (`user_id`,`word_id`),
  KEY `idx_progress_user_type` (`user_id`,`type_id`,`passed_at`),
  KEY `idx_progress_reviewed` (`user_id`,`last_reviewed_at`),
  CONSTRAINT `fk_progress_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_progress_word_type` FOREIGN KEY (`word_id`,`type_id`) REFERENCES `words` (`word_id`,`type_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5) 打卡流水（逐次学习行为；event_type 区分新学/复习/练习；revoked_at 软撤销）
--    【M1 契约定论】《建议》问题四与"同词同日可复习多次"存在规格内矛盾，定论（方案 a）：
--    - uk_user_word_event_date 保证同词同行为同日只计一条流水（防重复计数，问题四要求）；
--    - 每词复习次数的权威计数 = user_word_progress.review_count（后端每次复习动作直接 +1）；
--    - 今日复习词数 = 当日有效 review 流水的 COUNT(DISTINCT word_id)；
--    - 后端插入流水用 INSERT IGNORE / ON DUPLICATE KEY UPDATE 幂等写入。
--    word 复合外键无 ON DELETE（RESTRICT）：防误删仍有进度/流水的单词。
DROP TABLE IF EXISTS `checkin_records`;
CREATE TABLE `checkin_records` (
  `record_id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `word_id` bigint NOT NULL,
  `type_id` bigint NOT NULL COMMENT '冗余词库ID；与 word_id 一致由复合外键保证',
  `event_type` enum('learn','review','practice') NOT NULL COMMENT '学习行为类型（问题四）',
  `study_date` date NOT NULL COMMENT '行为所属日期',
  `idempotency_key` varchar(64) DEFAULT NULL COMMENT '客户端幂等键（契约：每动作一个键）；缺省不带键则不做防重（NULL 不受唯一键约束）',
  `checkin_time` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `revoked_at` datetime(6) DEFAULT NULL COMMENT '撤销时间；NULL=有效流水。契约：撤销=置 revoked_at 为撤销时间（或物理 DELETE），勿插入同槽位新行',
  PRIMARY KEY (`record_id`),
  UNIQUE KEY `uk_user_word_event_date` (`user_id`,`word_id`,`event_type`,`study_date`) COMMENT '同词同行为同日只计一条流水；复习次数权威计数在 user_word_progress.review_count',
  UNIQUE KEY `uk_user_idempotency` (`user_id`,`idempotency_key`),
  KEY `idx_records_user_type_date` (`user_id`,`type_id`,`study_date`),
  KEY `idx_records_user_date` (`user_id`,`study_date`),
  CONSTRAINT `fk_records_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_records_word_type` FOREIGN KEY (`word_id`,`type_id`) REFERENCES `words` (`word_id`,`type_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6) 打卡计划（每用户 × 每词库独立一份）
DROP TABLE IF EXISTS `checkin_plans`;
CREATE TABLE `checkin_plans` (
  `plan_id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `type_id` bigint NOT NULL,
  `words_per_day` int NOT NULL COMMENT '20~200，服务端校验',
  `start_date` date NOT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'active' COMMENT 'active/paused/completed',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`plan_id`),
  UNIQUE KEY `uk_user_type` (`user_id`,`type_id`),
  CONSTRAINT `fk_checkin_plans_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_checkin_plans_type` FOREIGN KEY (`type_id`) REFERENCES `word_types` (`type_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7) 用户已选词库（一人一条，upsert 维护）
DROP TABLE IF EXISTS `user_selected_types`;
CREATE TABLE `user_selected_types` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `type_id` bigint NOT NULL,
  `selected_date` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user` (`user_id`),
  CONSTRAINT `fk_selected_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_selected_type` FOREIGN KEY (`type_id`) REFERENCES `word_types` (`type_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================================
-- 第二部分 · 其他模块（19 张表，线上实测形态 + 统一外键策略，回灌原数据）
--            （users 已移至第〇部分，保证外键依赖顺序）
-- ============================================================================

-- ============ 时间表模块 ============
DROP TABLE IF EXISTS `plans`;
CREATE TABLE `plans` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `date` date NOT NULL,
  `title` varchar(255) NOT NULL,
  `description` varchar(500) DEFAULT NULL,
  `category` varchar(255) NOT NULL DEFAULT '其他',
  `priority` varchar(255) NOT NULL DEFAULT 'medium',
  `start_time` varchar(255) DEFAULT NULL,
  `end_time` varchar(255) DEFAULT NULL,
  `if_completed` tinyint(1) NOT NULL DEFAULT '0',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_plans_user` (`user_id`),
  CONSTRAINT `fk_plans_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============ 好友模块 ============
DROP TABLE IF EXISTS `friends`;
CREATE TABLE `friends` (
  `relation_id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `friend_id` bigint NOT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`relation_id`),
  CONSTRAINT `fk_friends_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_friends_friend` FOREIGN KEY (`friend_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

DROP TABLE IF EXISTS `friend_requests`;
CREATE TABLE `friend_requests` (
  `request_id` bigint NOT NULL AUTO_INCREMENT,
  `sender_id` bigint NOT NULL,
  `receiver_id` bigint NOT NULL,
  `status` varchar(255) DEFAULT 'pending',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`request_id`),
  CONSTRAINT `fk_friend_requests_sender` FOREIGN KEY (`sender_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_friend_requests_receiver` FOREIGN KEY (`receiver_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============ 消息模块 ============
DROP TABLE IF EXISTS `messages`;
CREATE TABLE `messages` (
  `message_id` bigint NOT NULL AUTO_INCREMENT,
  `sender_id` bigint NOT NULL,
  `receiver_id` bigint NOT NULL,
  `content` varchar(500) NOT NULL,
  `if_read` tinyint(1) DEFAULT '0',
  `sent_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`message_id`),
  CONSTRAINT `fk_messages_sender` FOREIGN KEY (`sender_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_messages_receiver` FOREIGN KEY (`receiver_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============ 课程模块 ============
DROP TABLE IF EXISTS `courses`;
CREATE TABLE `courses` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(255) NOT NULL,
  `description` varchar(500) DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `cover_image` varchar(255) DEFAULT NULL,
  `level` varchar(16) DEFAULT NULL,
  `tag` varchar(32) DEFAULT NULL,
  `video_url` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

DROP TABLE IF EXISTS `user_course_favorite`;
CREATE TABLE `user_course_favorite` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `course_id` bigint NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_course` (`user_id`,`course_id`),
  CONSTRAINT `fk_course_fav_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_course_fav_course` FOREIGN KEY (`course_id`) REFERENCES `courses` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

DROP TABLE IF EXISTS `user_course_progress`;
CREATE TABLE `user_course_progress` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `completed_at` datetime(6) DEFAULT NULL,
  `course_id` bigint NOT NULL,
  `last_accessed_at` datetime(6) DEFAULT NULL,
  `status` varchar(16) NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_course` (`user_id`,`course_id`),
  CONSTRAINT `fk_course_prog_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_course_prog_course` FOREIGN KEY (`course_id`) REFERENCES `courses` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============ 题库模块（新版 questionbank，线上形态） ============
DROP TABLE IF EXISTS `exam_papers`;
CREATE TABLE `exam_papers` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `name` varchar(255) NOT NULL COMMENT '试卷名称，例：2023年6月 CET-4 第一套',
  `category` varchar(32) NOT NULL COMMENT '分类：CET4, CET6, TOEFL, IELTS, KY',
  `year` int DEFAULT NULL,
  `difficulty` int DEFAULT NULL,
  `status` int DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_category` (`category`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- questions 保持两代题库实体的合并形态；旧实体列补 DEFAULT（《整体设计》§2.3）
DROP TABLE IF EXISTS `questions`;
CREATE TABLE `questions` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `paper_id` bigint unsigned NOT NULL COMMENT '归属哪套试卷',
  `section_type` enum('listening','reading','writing','speaking') NOT NULL,
  `section_name` varchar(100) DEFAULT NULL,
  `title` varchar(255) DEFAULT NULL,
  `material_text` longtext,
  `material_image` varchar(500) DEFAULT NULL,
  `audio_url` varchar(500) DEFAULT NULL,
  `audio_start_sec` int DEFAULT '0',
  `audio_end_sec` int DEFAULT '0',
  `sort_order` int DEFAULT '0',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `content` varchar(500) NOT NULL DEFAULT '',
  `difficulty` varchar(255) NOT NULL DEFAULT 'medium',
  `preview` varchar(500) DEFAULT NULL,
  `related_chapter` varchar(255) DEFAULT NULL,
  `related_course_id` varchar(255) DEFAULT NULL,
  `tags` varchar(500) DEFAULT NULL,
  `type` varchar(255) NOT NULL DEFAULT 'reading',
  PRIMARY KEY (`id`),
  KEY `idx_paper_section` (`paper_id`,`section_type`),
  CONSTRAINT `fk_questions_paper` FOREIGN KEY (`paper_id`) REFERENCES `exam_papers` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

DROP TABLE IF EXISTS `question_sub_items`;
CREATE TABLE `question_sub_items` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `parent_question_id` bigint unsigned NOT NULL COMMENT '关联 questions 表',
  `content` text,
  `item_type` varchar(32) DEFAULT 'choice',
  `options` json DEFAULT NULL COMMENT '选项列表 [{"key":"A","value":"..."}]，填空/作文题为 NULL',
  `answer` json DEFAULT NULL COMMENT '标准答案，JSON 以支持多选/同义答案',
  `explanation` text,
  `score_value` decimal(4,1) DEFAULT '1.0',
  `sort_order` int DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `parent_question_id` (`parent_question_id`),
  CONSTRAINT `fk_sub_items_parent` FOREIGN KEY (`parent_question_id`) REFERENCES `questions` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- user_id 改为 signed bigint（原 unsigned，无法与 users.user_id 建外键；值域无影响）
DROP TABLE IF EXISTS `user_exam_records`;
CREATE TABLE `user_exam_records` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `paper_id` bigint unsigned NOT NULL COMMENT '未建外键：与线上形态一致，历史答题记录不随试卷删除',
  `mode` enum('full_paper','single_part') DEFAULT 'full_paper',
  `target_question_id` bigint unsigned DEFAULT NULL,
  `status` enum('ongoing','completed','graded') DEFAULT 'ongoing',
  `total_score` decimal(5,2) DEFAULT '0.00',
  `started_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `completed_at` timestamp NULL DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_record_user` (`id`,`user_id`) COMMENT '联合外键目标（《建议》：答题明细 user_id 与记录一致）',
  KEY `idx_user_paper` (`user_id`,`paper_id`),
  KEY `idx_user_mode` (`user_id`,`mode`),
  CONSTRAINT `fk_exam_records_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

DROP TABLE IF EXISTS `user_answer_details`;
CREATE TABLE `user_answer_details` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `record_id` bigint unsigned NOT NULL,
  `sub_item_id` bigint unsigned NOT NULL COMMENT '未建外键：与线上形态一致，答题明细不随小题删除',
  `user_id` bigint NOT NULL COMMENT '冗余字段；与所属答题记录一致性由联合外键保证（《建议》）',
  `user_content` text,
  `is_correct` int DEFAULT NULL,
  `score_obtained` decimal(4,1) DEFAULT '0.0',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_record` (`record_id`),
  KEY `idx_user_stats` (`user_id`,`is_correct`,`created_at`),
  CONSTRAINT `fk_answer_detail_record_user` FOREIGN KEY (`record_id`,`user_id`) REFERENCES `user_exam_records` (`id`,`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

DROP TABLE IF EXISTS `user_favorites`;
CREATE TABLE `user_favorites` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `question_id` bigint unsigned DEFAULT NULL COMMENT '收藏题目ID',
  `paper_id` bigint unsigned DEFAULT NULL COMMENT '收藏试卷ID',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_question` (`user_id`,`question_id`),
  UNIQUE KEY `uk_user_paper` (`user_id`,`paper_id`),
  KEY `question_id` (`question_id`),
  KEY `paper_id` (`paper_id`),
  CONSTRAINT `fk_favorites_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_favorites_question` FOREIGN KEY (`question_id`) REFERENCES `questions` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_favorites_paper` FOREIGN KEY (`paper_id`) REFERENCES `exam_papers` (`id`) ON DELETE CASCADE,
  CONSTRAINT `chk_favorites_single_target` CHECK (((`question_id` IS NOT NULL AND `paper_id` IS NULL) OR (`question_id` IS NULL AND `paper_id` IS NOT NULL)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============ 题库模块（旧版遗留实体，表空但保留） ============
DROP TABLE IF EXISTS `question_items`;
CREATE TABLE `question_items` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `question_id` varchar(255) NOT NULL,
  `question_text` varchar(500) NOT NULL,
  `question_type` varchar(255) NOT NULL,
  `options` varchar(500) DEFAULT NULL,
  `answer` varchar(255) NOT NULL,
  `explanation` varchar(500) DEFAULT NULL,
  `order_num` int NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

DROP TABLE IF EXISTS `user_question_records`;
CREATE TABLE `user_question_records` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `question_id` varchar(255) NOT NULL,
  `status` varchar(255) DEFAULT 'not-done',
  `last_result` varchar(255) DEFAULT NULL,
  `last_attempt_date` timestamp NULL DEFAULT NULL,
  `correct_count` int DEFAULT NULL,
  `wrong_count` int DEFAULT NULL,
  `is_favorited` tinyint(1) DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_question_records_user` (`user_id`),
  CONSTRAINT `fk_question_records_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============ 生词本（题库子服务；word_id 逻辑引用，不建外键） ============
DROP TABLE IF EXISTS `user_vocabulary`;
CREATE TABLE `user_vocabulary` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `word_id` bigint NOT NULL COMMENT '逻辑引用单词ID，允许记录词库外单词——按《建议》问题六不建 words 外键',
  `translation` varchar(255) DEFAULT NULL,
  `source_question_id` varchar(255) DEFAULT NULL,
  `if_mastered` tinyint(1) DEFAULT '0',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_vocab_user` (`user_id`),
  CONSTRAINT `fk_vocab_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============ 设置模块 ============
DROP TABLE IF EXISTS `user_settings`;
CREATE TABLE `user_settings` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `check_in_reminder` bit(1) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `daily_goal` int DEFAULT NULL,
  `dark_mode` bit(1) DEFAULT NULL,
  `font_size` varchar(50) DEFAULT NULL,
  `friend_request_mode` varchar(255) DEFAULT NULL,
  `language` varchar(50) DEFAULT NULL,
  `message_reminder` bit(1) DEFAULT NULL,
  `options` json DEFAULT NULL,
  `profile_visibility` varchar(255) DEFAULT NULL,
  `remind_time` varchar(10) DEFAULT NULL,
  `review_strategy` varchar(255) DEFAULT NULL,
  `share_score` bit(1) DEFAULT NULL,
  `suggestions_reminder` bit(1) DEFAULT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `user_id` bigint NOT NULL,
  `vocabulary_difficulty` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_id` (`user_id`),
  CONSTRAINT `fk_settings_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============ AI 对话模块 ============
DROP TABLE IF EXISTS `ai_chat_sessions`;
CREATE TABLE `ai_chat_sessions` (
  `session_id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `title` varchar(255) DEFAULT NULL,
  `updated_at` datetime(6) NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`session_id`),
  KEY `idx_chat_sessions_user` (`user_id`),
  CONSTRAINT `fk_chat_sessions_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

DROP TABLE IF EXISTS `ai_chat_messages`;
CREATE TABLE `ai_chat_messages` (
  `message_id` bigint NOT NULL AUTO_INCREMENT,
  `content` longtext NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `role` varchar(50) NOT NULL,
  `session_id` bigint NOT NULL,
  PRIMARY KEY (`message_id`),
  KEY `idx_chat_messages_session` (`session_id`),
  CONSTRAINT `fk_chat_messages_session` FOREIGN KEY (`session_id`) REFERENCES `ai_chat_sessions` (`session_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET FOREIGN_KEY_CHECKS = 1;

-- ============================================================================
-- 【词汇类型种子与词库数据】前端 WORD_TYPES/WORD_TYPE_STYLES 硬编码依赖 type_id 1~4。
-- 词库数据（种子 + words 9513 行 + word_senses 19316 行）已固化在同目录
-- word_data.sql，由 import_mysql.bat 第 5 步在本文件之后执行 —— 保证导入顺序契约：
-- 先 word_types（显式 type_id 1~4，顺序不变）再 words（words.type_id 有外键，
-- 类型行缺失会报 1452）最后 word_senses。
-- 下面注释保留作契约参考，勿启用（与 word_data.sql 重复）：
-- ============================================================================
-- INSERT INTO `word_types` (`type_id`, `name`, `description`, `total_words`) VALUES
--   (1, '基础词汇', '初级词汇基础', 0),
--   (2, '四级词汇', '大学英语四级', 0),
--   (3, '六级词汇', '大学英语六级', 0),
--   (4, '托福雅思词汇', '出国考试必备', 0);
