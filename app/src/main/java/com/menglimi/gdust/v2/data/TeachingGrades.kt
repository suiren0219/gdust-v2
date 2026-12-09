package com.menglimi.gdust.v2.data

enum class GradeSource(val label: String, val service: SchoolService) {
    PORTAL("学校门户", SchoolService.PORTAL),
    TEACHING("教务系统", SchoolService.TEACHING),
}

/** 教务原文；成绩可能是「合格」「缓考」等文本，不据此推导平均绩点。 */
data class TeachingGrade(
    val year: String,
    val semester: String,
    val yearLabel: String,
    val semesterLabel: String,
    val courseCode: String,
    val courseName: String,
    val courseNature: String,
    val score: String,
    val credits: String,
    val gradePoint: String,
    val creditGradePoint: String,
    val examType: String,
    val department: String,
    val courseCategory: String? = null,
    val courseAttribute: String? = null,
    val assessmentMethod: String? = null,
    val teachingClass: String? = null,
    val teacher: String? = null,
    val degreeCourse: String? = null,
    val courseMark: String? = null,
)

/** 完整查询结果；平均绩点仅使用学校返回值，不从课程成绩推导。 */
data class GradeReport(val entries: List<TeachingGrade>, val total: Int, val averageGradePoint: String? = null) {
    init {
        require(total >= 0 && entries.size == total) { "成绩数据尚未完整加载" }
    }
}

internal enum class GradeFailure(val message: String) {
    PORTAL_STRUCTURE("门户返回的成绩格式暂不支持，请在官方成绩页面查看"),
    PORTAL_RESPONSE("门户暂时无法返回成绩，请稍后重试"),
    PORTAL_SUBSCRIPTION("学校目前仅开放钉钉成绩订阅，门户查询已暂停；请在官方成绩页面订阅，或切换教务系统查询"),
    FORM("教务成绩查询页缺少必要信息，请在教务网页打开「学生成绩查询」后重试"),
    HTML("教务返回了网页，未能取得成绩；请在教务网页确认后重试"),
    STRUCTURE("教务返回的成绩格式暂不支持，请在教务网页查看"),
    INCOMPLETE("成绩分页不完整或已发生变化，请重新查询"),
    LIMIT("成绩条数超出单次读取范围，请在教务网页查看"),
    TERM_UNAVAILABLE("教务页面暂未提供所选学年或学期，请调整后重试"),
    TERM_MISMATCH("教务返回的成绩与所选学期不一致，请重新查询"),
    RESPONSE("教务暂时无法返回成绩，请稍后重试"),
}

/** 消息仅来自固定文案，避免把服务器响应或个人信息带入状态提示。 */
internal class GradeLoadException(val reason: GradeFailure) : Exception(reason.message)
