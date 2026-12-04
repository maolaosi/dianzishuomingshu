# 产品电子说明书系统（第八组 · 软件工程实验）

本项目采用 **增量开发模型** 构建随产品交付的桌面电子说明书系统（技术栈：**Java 21 · Swing/Java2D 极简无框视觉体系 · Spring IoC 四层架构 · Jackson**）。

## 目录结构

- `demo-java/`：产品电子说明书系统 Java 主工程（当前已完成 **阶段 0 + 增量 1：基础文字说明书**）
- `实验文档/`：可行性分析、项目计划、需求收集、需求规格说明书（SRS）、软件设计说明书（SDD）等课程文档

## 环境要求

- JDK 21 及以上
- Maven 3.9+

## 快速构建与运行

```bash
cd demo-java
mvn clean package -DskipTests

# 启动阅读界面（浅色 / 深色）
java -jar target/product-manual-demo-1.0.0.jar
java -jar target/product-manual-demo-1.0.0.jar --dark

# 运行增量 1 自动化验收自检（UR-01 ~ UR-04）
java -jar target/product-manual-demo-1.0.0.jar --smoke
```
