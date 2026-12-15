---
name: stop
description: Parar o Worksite que o /run arrancou (backend 8080 + Backoffice 5173) — na conversa que fez o /run, termina as tarefas em background pelos IDs; noutra conversa, encontra os processos que escutam nas portas, confirma pela linha de comando (e pelos pais) que pertencem à pasta do projeto, e só então os mata — nunca por nome às cegas; no fim confirma por fora que as portas fecharam. Usar quando é preciso parar, desligar ou matar a app, libertar as portas, ou quando a Workflow App escreve /stop no terminal do /run.
---

Read `${CLAUDE_PROJECT_DIR}/docs/skills/process/skill-stop.md` in full and follow it step by step.

If asked to update this checklist, edit the vault file above, not this pointer.
