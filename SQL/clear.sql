-- PostgreSQL 清理脚本。
-- 按外键依赖反序删除表，子表先删、父表后删。

set search_path to db_kat_search_library;