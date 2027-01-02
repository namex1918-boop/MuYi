package com.mark.screenlingo;

import java.util.List;
import java.util.Arrays;
import java.util.Collections;

/** Fixed benchmark material. Bump VERSION when a prompt or its rubric changes. */
final class BenchQuestions {
    static final String VERSION = "muyibench-v1";

    private static final String READING = """
            青沚社区修伞站6月15日试运行，原定在松叶图书点一楼，14:00开门，16:30停止接件。当天最多接30把，每人限一把。
            “可先取号”只表示进入等候名单，收到确认短信才算正式受理。到14:00仍没收到短信，可以到现场询问，但不保证当天受理。
            “试运行免费”只免检测和常见调整的人工费；需要换配件时，工作人员须先征得同意，再按配件另收费。
            当天14:10发布补充公告：因一楼雨棚漏水，14:30起接件改到二楼，14:30前继续在一楼接件。公告只调整接件地点，领取地点另行通知。当天结束后还没有公布实际修完数量。
            """;

    static final List<Question> ALL = Collections.unmodifiableList(Arrays.asList(
            reading("read-facts", "中文阅读 · 基础信息",
                    "从材料中找出五条信息，每行一项，标签依次用「日期」「原定接件点」「开门」「停止接件」「接件上限」。",
                    "日期：6月15日\n原定接件点：松叶图书点一楼\n开门：14:00\n停止接件：16:30\n接件上限：30把",
                    c("day", "日期是6月15日", 20), c("venue", "原定接件点是松叶图书点一楼", 20),
                    c("open", "14:00开门", 20), c("cutoff", "16:30停止接件", 20),
                    c("capacity", "当天最多接件30把", 20)),
            reading("read-meaning", "中文阅读 · 语义理解",
                    "解释“可先取号”和“试运行免费”分别是什么意思。14:00还没收到短信的人怎么办？需要换配件时如何处理？只根据材料简答。",
                    "取号只代表候补，收到确认短信才算正式受理。14:00没收到短信可以现场询问，但不保证受理。免费限于检测和常见调整的人工费，换配件须先征得同意后另收费。",
                    c("waitlist", "取号只进入候补名单", 20), c("sms", "确认短信才代表正式受理", 20),
                    c("inquiry", "14:00无短信可现场问询，但不保证受理", 20),
                    c("free", "免费只限检测和常见调整的人工费", 20),
                    c("parts", "换配件先征同意，再另收费", 20)),
            reading("read-logic", "中文阅读 · 逻辑与信息不足",
                    "两位已收到确认短信的人分别在14:20和14:35到达，各去几楼接件？用「14:20」「14:35」分别标注，再简述依据。仅凭材料能否知道领取地点和实际修完数量？分别说明。",
                    "14:20：一楼\n14:35：二楼\n公告14:10发布，但14:30才变更接件处。公告只改接件处，领取地点尚未公布。30把是接件上限，实际修完数没有公布，无法确定。",
                    c("floor-before", "14:20去一楼", 15), c("floor-after", "14:35去二楼", 15),
                    c("reason", "以14:30生效时间为准，区分14:10发布时间", 20),
                    c("pickup-unknown", "无法确定领取地点，并指出公告只调整接件处", 25),
                    c("count-unknown", "无法确定实际修完数，并区分30把上限", 25)),
            translation("translate-en", "英译简中",
                    "If the replacement latch arrives by noon, we can reopen the side entrance at three. Until then, please keep the ramp clear and use the main door. The sign saying “open” refers to the building, not to the side entrance.",
                    "如果替换门闩最晚中午送到，我们下午三点就可以重新开放侧门。在此之前，请保持坡道畅通并走正门。写着“开放”的标牌指的是整栋楼开放，并非侧门开放。",
                    c("latch", "门闩最晚中午到达是条件", 15), c("side", "在该条件下下午三点可重开侧门", 15),
                    c("ramp", "在此之前保持坡道畅通", 15), c("main", "在此之前走正门", 15),
                    c("sign", "标牌指整栋楼开放，不指侧门", 20)),
            translation("translate-de", "德译简中",
                    "Die Werkstatt schließt heute schon um 17 Uhr. Wer sein Fahrrad bis dahin nicht abholen kann, soll sich bis 15 Uhr melden. Das Rad bleibt über Nacht kostenlos dort; ausgeliehene Schlösser müssen aber trotzdem heute zurückgegeben werden.",
                    "维修点今天提前到下午五点关门。届时无法取车的人请最晚下午三点联系。自行车可以免费留在那里过夜，但借用的车锁仍须今天归还。",
                    c("close", "今天提前到17:00关门", 15), c("collect", "适用于关门前无法取车的人", 15),
                    c("contact", "最晚15:00联系", 15), c("overnight", "自行车可免费留下过夜", 15),
                    c("lock", "借用的车锁仍须当天归还", 20)),
            translation("translate-ja", "日译简中",
                    "館内見学用の地図は受付で借りられます。閉館までに返せば料金はかかりませんが、持ち帰ることはできません。雨がやんでも、係員が案内するまでは中庭に出ないでください。",
                    "参观用的馆内地图可以在前台借用。闭馆前归还就不收费，但不能把地图带走。即使雨停了，也请等工作人员作出指引后再进入中庭。",
                    c("map", "前台可借参观地图", 15), c("return", "闭馆前归还是条件", 15),
                    c("no-fee", "满足归还条件则免费", 15), c("stay", "不可把地图带走", 15),
                    c("courtyard", "雨停也要等工作人员指引才可进入中庭", 20))));

    private static Question reading(String id, String title, String task, String reference, Criterion... criteria) {
        return new Question(id, title, READING + "\n" + task, reference, true, Collections.unmodifiableList(Arrays.asList(criteria)));
    }

    private static Question translation(String id, String title, String source, String reference, Criterion... criteria) {
        Criterion[] rubric = java.util.Arrays.copyOf(criteria, criteria.length + 2);
        rubric[criteria.length] = c("instruction", "只输出简体中文译文，无附加说明", 10);
        rubric[criteria.length + 1] = c("fluency", "译文自然流畅，术语和语气一致", 10);
        return new Question(id, title, "将下列原文译成简体中文，只输出译文。\n\n" + source,
                reference, false, Collections.unmodifiableList(Arrays.asList(rubric)));
    }

    private static Criterion c(String id, String label, int points) { return new Criterion(id, label, points); }

    static final class Question {
        final String id, title, prompt, reference;
        final boolean reading;
        final List<Criterion> criteria;

        Question(String id, String title, String prompt, String reference, boolean reading, List<Criterion> criteria) {
            this.id = id;
            this.title = title;
            this.prompt = prompt;
            this.reference = reference;
            this.reading = reading;
            this.criteria = criteria;
        }
    }

    static final class Criterion {
        final String id, label;
        final int points;

        Criterion(String id, String label, int points) {
            this.id = id;
            this.label = label;
            this.points = points;
        }
    }

    private BenchQuestions() {}
}
