package com.pp.photoprocessor.data.ai

data class AiModelOption(
    val id: String,
    val label: String,
    val description: String
)

object AiModelCatalog {
    val visionModels = listOf(
        AiModelOption(
            id = "glm-5v-turbo",
            label = "GLM-5V-Turbo",
            description = "最新多模态 Coding 基座，视觉理解、空间推理与复杂任务能力更强"
        ),
        AiModelOption(
            id = "glm-4.6v",
            label = "GLM-4.6V",
            description = "高质量视觉推理，支持长上下文与工具调用"
        ),
        AiModelOption(
            id = "glm-4.6v-flash",
            label = "GLM-4.6V-Flash（免费）",
            description = "默认推荐，免费、速度快，支持视觉推理"
        ),
        AiModelOption(
            id = "glm-4.6v-flashx",
            label = "GLM-4.6V-FlashX",
            description = "Flash 增强版本，适合较高并发的视觉分析"
        ),
        AiModelOption(
            id = "glm-4.5v",
            label = "GLM-4.5V",
            description = "上一代高质量视觉推理模型"
        ),
        AiModelOption(
            id = "glm-4.1v-thinking-flashx",
            label = "GLM-4.1V-Thinking-FlashX",
            description = "轻量视觉推理增强版，适合复杂场景理解"
        ),
        AiModelOption(
            id = "glm-4.1v-thinking-flash",
            label = "GLM-4.1V-Thinking-Flash（免费）",
            description = "免费视觉推理模型，适合通用多模态理解"
        ),
        AiModelOption(
            id = "glm-4v-flash",
            label = "GLM-4V-Flash（免费）",
            description = "基础免费图像理解模型，输出长度较短"
        )
    )
}
