-- =============================================================
-- V58__role_site_manager.sql
-- Quarta role: o gestor de obra, dono de uma folha de caixa.
--
-- Hoje NÃO entra na app — é um perfil sem auth_user_id, criado
-- por POST /employees/site-managers. O convite, /auth/admin/create
-- e a mudança de role recusam-na (USER_037). Ver
-- notes/roadmap/folha-de-caixa.md e docs/security.md.
--
-- Sozinha num ficheiro pelo mesmo motivo da V47: ADD VALUE não
-- pode ser usado na mesma transação em que é criado.
-- =============================================================

alter type worksite.role_enum add value if not exists 'SITE_MANAGER';
