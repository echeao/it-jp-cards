package com.example.data

import com.example.model.CardQuiz
import com.example.model.StudyCard
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Provides a curated set of 16 IT Japanese vocabulary cards distributed across the last 7 days
 * (5 cards for today + 11 history cards across the past 6 days) for immediate testing of
 * flashcards, quiz, TTS, quick-swipe marking, 7-day trend chart, history search/filter, and backup.
 * None of these terms overlap with the built-in 20-card offline deck.
 */
object SampleTestDataProvider {

    private data class SeedSpec(
        val id: String,
        val dayOffset: Int,
        val orderInDay: Int,
        val isMastered: Boolean,
        val isFavorite: Boolean = false,
        val category: String,
        val targetTerm: String,
        val kanaReading: String,
        val meaningCn: String,
        val exampleSentence: String,
        val exampleKana: String,
        val exampleTranslation: String,
        val logicBreakdown: String,
        val quiz: CardQuiz,
    )

    fun buildSampleCards(nowMillis: Long = System.currentTimeMillis()): List<StudyCard> {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return seedSpecs.map { spec ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, spec.dayOffset)
            }
            val dateKey = dateFormat.format(cal.time)
            val createdAt = cal.timeInMillis - (spec.orderInDay * 60_000L)
            StudyCard(
                id = spec.id,
                createdDate = dateKey,
                createdAtMillis = createdAt,
                category = spec.category,
                targetTerm = spec.targetTerm,
                kanaReading = spec.kanaReading,
                meaningCn = spec.meaningCn,
                exampleSentence = spec.exampleSentence,
                exampleKana = spec.exampleKana,
                exampleTranslation = spec.exampleTranslation,
                logicBreakdown = spec.logicBreakdown,
                quiz = spec.quiz,
                isMastered = spec.isMastered,
                isFavorite = spec.isFavorite,
            )
        }.sortedByDescending { it.createdAtMillis }
    }

    private val seedSpecs: List<SeedSpec> = listOf(
        // ==================== 今日卡片 (5张: 3待复习 + 2已掌握) ====================
        SeedSpec(
            id = "sample-card-01",
            dayOffset = 0,
            orderInDay = 0,
            isMastered = false,
            isFavorite = true,
            category = "仕様書読解",
            targetTerm = "〜に準拠する",
            kanaReading = "にじゅんきょする",
            meaningCn = "遵循…标准 / 符合…规范",
            exampleSentence = "日時のフォーマットはISO 8601に準拠する形式とすること。",
            exampleKana = "にちじのふぉーまっとはあいえすおーはちろくぜろいちにじゅんきょするけいしきとすること。",
            exampleTranslation = "日期时间格式需采用符合 ISO 8601 规范的形式。",
            logicBreakdown = "式样书强制标准用语，表示必须严格按照既定标准（RFC、ISO、社内编码规范等）实现，不能自行变通。比「〜に従う」更具技术标准感。",
            quiz = CardQuiz(
                question = "接口文档写着「レスポンス形式はREST設計ガイドラインに準拠する」，说明什么？",
                options = listOf(
                    "可以自由设计任意非标准 JSON 结构",
                    "响应格式必须严格符合 REST 设计指南规范",
                    "仅在测试环境遵守该指南",
                ),
                correctIndex = 1,
                explanation = "「〜に準拠する」表示以某项权威标准或内部规范为依据并严格遵守。",
            ),
        ),
        SeedSpec(
            id = "sample-card-02",
            dayOffset = 0,
            orderInDay = 1,
            isMastered = false,
            category = "コードコメント・設計書",
            targetTerm = "冗長化",
            kanaReading = "じょうちょうか",
            meaningCn = "冗余化 / 高可用热备设计",
            exampleSentence = "単一障害点をなくすため、DBサーバーをマルチAZで冗長化する。",
            exampleKana = "たんいつしょうがいてんをなくすため、でぃーびーさーばーをまるちえーぜっとでじょうちょうかする。",
            exampleTranslation = "为消除单点故障，对数据库服务器采用多可用区冗余化部署。",
            logicBreakdown = "注意语境差异！聊代码时「冗長なコード」是贬义（代码啰嗦重复）；但在系统架构与基本设计书中，「冗長化（冗余化）」是褒义，指通过主备/多活提高可用性。",
            quiz = CardQuiz(
                question = "基础架构设计书提到「ロードバランサーを冗長化する」，核心目标是？",
                options = listOf(
                    "故意写重复代码增加体积",
                    "部署多节点备份以防止单点故障、提升高可用性",
                    "把日志输出改得更长更详细",
                ),
                correctIndex = 1,
                explanation = "架构语境中的「冗長化」指冗余容灾设计（Redundancy），常与「単一障害点（SPOF）」搭配出现。",
            ),
        ),
        SeedSpec(
            id = "sample-card-03",
            dayOffset = 0,
            orderInDay = 2,
            isMastered = false,
            isFavorite = true,
            category = "障害報告・原因分析",
            targetTerm = "ボトルネック",
            kanaReading = "ぼとるねっく",
            meaningCn = "性能瓶颈（系统吞吐受限环节）",
            exampleSentence = "負荷試験の結果、一覧検索クエリが全体のボトルネックになっていることが判明した。",
            exampleKana = "ふかしけんのけっか、いちらんけんさくくえりがぜんたいのぼとるねっくになっていることがはんめいした。",
            exampleTranslation = "压测结果显示，列表检索 SQL 查询已成为整体性能瓶颈。",
            logicBreakdown = "性能调优与故障复盘高频词，常搭配「ボトルネックを特定する（定位瓶颈）」「ボトルネックを解消する（消除瓶颈）」。",
            quiz = CardQuiz(
                question = "汇报性能排查结论「DBのI/Oがボトルネックになっています」表示？",
                options = listOf(
                    "数据库磁盘 I/O 成为卡住整体性能的关键瓶颈",
                    "数据库连接已完全断开",
                    "数据库存储空间完全充足",
                ),
                correctIndex = 0,
                explanation = "ボトルネック（Bottleneck）指制约整个系统响应速度或吞吐量的最慢环节。",
            ),
        ),
        SeedSpec(
            id = "sample-card-04",
            dayOffset = 0,
            orderInDay = 3,
            isMastered = true,
            category = "Teams 仕様確認",
            targetTerm = "差し支えなければ",
            kanaReading = "さしつかえなければ",
            meaningCn = "如果您方便的话 / 若不介意的话",
            exampleSentence = "差し支えなければ、画面遷移の背景を少し教えていただけますでしょうか。",
            exampleKana = "さしつかえなければ、がめんせんいのはいけいをすこしおしえていただけますでしょうか。",
            exampleTranslation = "如果您方便的话，能否简单告知一下这个页面跳转设计的背景？",
            logicBreakdown = "非常得体的职场礼貌缓冲语。在 Teams 上向日本 PM 或客户询问需求背景、确认日程或请求分享资料时使用，给对方留足余地。",
            quiz = CardQuiz(
                question = "在 Teams 询问客户某项历史决策的原因时，开头加「差し支えなければ」的效果是？",
                options = listOf(
                    "显得语气强硬、催促对方立刻回复",
                    "礼貌委婉地表达“若方便/不涉密的话请告知”",
                    "表示自己已经不需要答案了",
                ),
                correctIndex = 1,
                explanation = "「差し支えなければ」用于询问或请求前，表达“如果没有不便之处的话”，极度得体。",
            ),
        ),
        SeedSpec(
            id = "sample-card-05",
            dayOffset = 0,
            orderInDay = 4,
            isMastered = true,
            category = "仕様書読解",
            targetTerm = "紐づける / 紐づく",
            kanaReading = "ひもづける / ひもづく",
            meaningCn = "关联・绑定（他动词 / 自动词）",
            exampleSentence = "注文データに顧客IDを紐づけて保存し、顧客に紐づく履歴を一覧表示する。",
            exampleKana = "ちゅうもんでーたにこきゃくあいでぃーをひもづけてほぞんし、こきゃくにひもづくりれきをいちらんひょうじする。",
            exampleTranslation = "将客户 ID 绑定到订单数据中保存，并列表展示与客户关联的历史记录。",
            logicBreakdown = "DB 与 API 规格书必考自他动词对：「AにBを紐づける（他动词，人为把 B 绑定到 A）」vs「Aに紐づくB（自动词，本身归属于/关联着 A 的 B）」，助词「を/が」切勿混用。",
            quiz = CardQuiz(
                question = "以下哪句正确使用了自动词「紐づく」来修饰“关联到该账户的卡片”？",
                options = listOf(
                    "アカウントを紐づくカード",
                    "アカウントに紐づくカード",
                    "アカウントが紐づけるカード",
                ),
                correctIndex = 1,
                explanation = "自动词「紐づく」搭配助词「に」，表示「Aに紐づくB（与 A 相关联的 B）」。",
            ),
        ),

        // ==================== 昨天 (dayOffset = -1, 2张: 2已掌握) ====================
        SeedSpec(
            id = "sample-card-06",
            dayOffset = -1,
            orderInDay = 0,
            isMastered = true,
            isFavorite = true,
            category = "コードコメント・設計書",
            targetTerm = "非推奨",
            kanaReading = "ひすいしょう",
            meaningCn = "不推荐使用 / 已废弃（Deprecated）",
            exampleSentence = "旧認証APIは次期バージョンで廃止予定のため非推奨とする。",
            exampleKana = "きゅうにんしょうえーぴーあいはじきばーじょんではいしよていのためひすいしょうとする。",
            exampleTranslation = "旧版认证 API 预计在下个版本废除，现标记为不推荐使用。",
            logicBreakdown = "对应代码注解 `@Deprecated`。反义词是「推奨（すいしょう，推荐）」，彻底移除叫「廃止（はいし，废止）」。写 KDoc / Javadoc 注释时高频出现。",
            quiz = CardQuiz(
                question = "文档中某接口标注「非推奨（代替APIあり）」，开发新功能时应如何处理？",
                options = listOf(
                    "优先选用新的替代 API，避免依赖即将废止的旧接口",
                    "必须强制使用该非推奨接口",
                    "说明该接口是最新推出的推荐版本",
                ),
                correctIndex = 0,
                explanation = "非推奨即 Deprecated，表示虽暂时兼容但不再推荐新代码调用，应迁移至替代方案。",
            ),
        ),
        SeedSpec(
            id = "sample-card-07",
            dayOffset = -1,
            orderInDay = 1,
            isMastered = true,
            category = "障害報告・原因分析",
            targetTerm = "メモリリーク",
            kanaReading = "めもりりーく",
            meaningCn = "内存泄漏",
            exampleSentence = "リスナーの解除漏れによりメモリリークが発生し、長時間稼働後にOOMで停止した。",
            exampleKana = "りすなーのかいじょもれによりめもりりーくがはっせいし、ちょうじかんかどうごにおーおーえむでていしした。",
            exampleTranslation = "因漏掉注销监听器导致内存泄漏，长时间运行后触发 OOM 崩溃。",
            logicBreakdown = "常见搭配：「解除漏れ（漏释放/漏注销）」「メモリ使用量が右肩上がりに増える（内存占用持续单调上升）」「ガベージコレクション（GC）」。",
            quiz = CardQuiz(
                question = "复盘报告中「リソース解放漏れによるメモリリーク」指代的技术原因是？",
                options = listOf(
                    "网络带宽被占满",
                    "资源未正确释放导致已分配内存无法回收",
                    "数据库密码过期",
                ),
                correctIndex = 1,
                explanation = "メモリリーク（Memory Leak）指程序未能及时释放不再使用的内存对象，导致内存持续增长直至溢出。",
            ),
        ),

        // ==================== 2天前 (dayOffset = -2, 2张: 2已掌握) ====================
        SeedSpec(
            id = "sample-card-08",
            dayOffset = -2,
            orderInDay = 0,
            isMastered = true,
            category = "Teams 仕様確認",
            targetTerm = "前倒し",
            kanaReading = "まえだおし",
            meaningCn = "提前（排期、交付或开始时间）",
            exampleSentence = "結合テストの開始を2日ほど前倒しできそうでしょうか。",
            exampleKana = "けつごうてすとのかいしをふつかほどまえだおしできそうでしょうか。",
            exampleTranslation = "集成测试的开始时间有可能提前两天左右吗？",
            logicBreakdown = "项目管理必备词！反义词是「後ろ倒し（うしろだおし，推迟/延后）」。两者都可以直接加「する」作动词使用。",
            quiz = CardQuiz(
                question = "PM 在群里问「リリースを1週間前倒しできますか？」，意思是？",
                options = listOf(
                    "能不能把发布延后一周",
                    "能不能把发布提前一周",
                    "能不能取消本次发布",
                ),
                correctIndex = 1,
                explanation = "「前倒し」表示把原定日程往前挪（提前），「後ろ倒し」才是推后。",
            ),
        ),
        SeedSpec(
            id = "sample-card-09",
            dayOffset = -2,
            orderInDay = 1,
            isMastered = true,
            category = "仕様書読解",
            targetTerm = "デフォルト値",
            kanaReading = "でふぉるとち",
            meaningCn = "默认值 / 缺省值",
            exampleSentence = "パラメータが未指定の場合、デフォルト値として30を設定する。",
            exampleKana = "ぱらめーたがみしていのばあい、でふぉるとちとしてさんじゅうをせっていする。",
            exampleTranslation = "参数未指定时，将 30 设为默认值。",
            logicBreakdown = "式样书表格字段常见列名，有时也写作「初期値（しょきち）」。区别在于「初期値」偏重对象/画面初始化时的初始状态，「デフォルト値」偏重缺省兜底值。",
            quiz = CardQuiz(
                question = "规格书写着「未入力時はデフォルト値を適用する」，代码应怎么处理空输入？",
                options = listOf(
                    "直接抛出空指针异常",
                    "回退使用规格指定的默认值",
                    "忽略整条请求",
                ),
                correctIndex = 1,
                explanation = "未输入或未传参时套用预先定义好的缺省值（デフォルト値）。",
            ),
        ),

        // ==================== 3天前 (dayOffset = -3, 2张: 1已掌握 + 1待复习) ====================
        SeedSpec(
            id = "sample-card-10",
            dayOffset = -3,
            orderInDay = 0,
            isMastered = false,
            category = "コードコメント・設計書",
            targetTerm = "保守性",
            kanaReading = "ほしゅせい",
            meaningCn = "可维护性（Maintainability）",
            exampleSentence = "条件分岐が深すぎるため、保守性を高める目的で関数を分割した。",
            exampleKana = "じょうけんぶんきがふかすぎるため、ほしゅせいをたかめるもくてきでかんすうをぶんかつした。",
            exampleTranslation = "由于条件嵌套过深，为提高可维护性拆分了函数。",
            logicBreakdown = "PR 描述与重构提案高频词，常与「可読性（かどくせい，可读性）」「拡張性（かくちょうせい，可扩展性）」并称代码质量三要素。",
            quiz = CardQuiz(
                question = "在 PR 说明中写「保守性向上のため共通処理を切り出しました」，说明本次改动主要是？",
                options = listOf(
                    "为了提升可维护性，把公共逻辑抽取了出来",
                    "为了加密用户隐私数据",
                    "为了兼容 IE 浏览器",
                ),
                correctIndex = 0,
                explanation = "「保守性向上」即提升代码长期维护和迭代的便利性。",
            ),
        ),
        SeedSpec(
            id = "sample-card-11",
            dayOffset = -3,
            orderInDay = 1,
            isMastered = true,
            category = "障害報告・原因分析",
            targetTerm = "デグレ（デグレード）",
            kanaReading = "でぐれ",
            meaningCn = "回归缺陷 / 改出新 Bug 导致旧功能坏掉",
            exampleSentence = "共通バリデーションの改修により、検索画面でデグレが発生していないか確認する。",
            exampleKana = "きょうつうばりでーしょんのかいしゅうにより、けんさくがめんででぐれがはっせいしていないかかくにんする。",
            exampleTranslation = "确认公共校验逻辑改造后，检索页面是否出现了回归缺陷。",
            logicBreakdown = "源自英文 Degrade，是日本开发与 QA 现场使用频率极高的缩写（动词「デグる」）。回归测试对应「回帰テスト / リグレッションテスト」。",
            quiz = CardQuiz(
                question = "QA 反馈「昨日の修正でログイン機能がデグレしています」，发生了什么？",
                options = listOf(
                    "登录页面打开速度变快了",
                    "昨天的改动把原本正常的登录功能改坏了（回归缺陷）",
                    "登录功能的翻译写错了",
                ),
                correctIndex = 1,
                explanation = "デグレ指修改或新增功能时无意间破坏了原本正常运行的既有功能。",
            ),
        ),

        // ==================== 4天前 (dayOffset = -4, 2张: 2已掌握) ====================
        SeedSpec(
            id = "sample-card-12",
            dayOffset = -4,
            orderInDay = 0,
            isMastered = true,
            category = "Teams 仕様確認",
            targetTerm = "齟齬",
            kanaReading = "そご",
            meaningCn = "理解偏差 / 认知不一致 / 脱节",
            exampleSentence = "フロントとバックエンド間でAPI仕様の認識に齟齬がないか確認したいです。",
            exampleKana = "ふろんととばっくえんどかんでえーぴーあいしようのにんしきにそごがないかかくにんしたいです。",
            exampleTranslation = "想确认一下前后端之间对 API 规格的理解是否存在偏差。",
            logicBreakdown = "书面和 Teams 极高频高级词，汉字笔画复杂但含义很精准。固定搭配：「認識に齟齬がある（存在理解偏差）」「齟齬を防ぐ（防止理解错位）」。",
            quiz = CardQuiz(
                question = "「仕様書と実装に齟齬が生じています」的意思是？",
                options = listOf(
                    "规格书与代码实现完全一致",
                    "规格书与实际代码实现之间存在出入/不一致",
                    "规格书已经翻译完成",
                ),
                correctIndex = 1,
                explanation = "「齟齬（そご）」表示双方认知或文档与实现之间出现偏差、吻合不上。",
            ),
        ),
        SeedSpec(
            id = "sample-card-13",
            dayOffset = -4,
            orderInDay = 1,
            isMastered = true,
            category = "仕様書読解",
            targetTerm = "上限値 / 下限値",
            kanaReading = "じょうげんち / かげんち",
            meaningCn = "上限值 / 下限值（数值区间边界）",
            exampleSentence = "タイムアウト秒数の上限値は60秒、下限値は1秒とする。",
            exampleKana = "たいむあうとびょうすうのじょうげんちはろくじゅうびょう、かげんちはいちびょうとする。",
            exampleTranslation = "超时秒数的上限值设为 60 秒，下限值设为 1 秒。",
            logicBreakdown = "编写输入校验与边界值测试用例（境界値テスト）必看词汇。注意确认规格对上限值/下限值本身是否允许（含む/含まない）。",
            quiz = CardQuiz(
                question = "校验规则写「設定可能な上限値を超えた場合はエラーとする」，上限值为 60 时，输入 60 会？",
                options = listOf(
                    "触发错误",
                    "合法通过（60 未超过上限值 60）",
                    "自动重置为 0",
                ),
                correctIndex = 1,
                explanation = "「上限値を超える」为严格大于（> 60），输入刚好等于上限值 60 是允许的。",
            ),
        ),

        // ==================== 5天前 (dayOffset = -5, 2张: 1已掌握 + 1待复习) ====================
        SeedSpec(
            id = "sample-card-14",
            dayOffset = -5,
            orderInDay = 0,
            isMastered = false,
            category = "コードコメント・設計書",
            targetTerm = "疎結合",
            kanaReading = "そけつごう",
            meaningCn = "松耦合（Loose Coupling）",
            exampleSentence = "テスト容易性を高めるため、インターフェースを介して疎結合な設計にする。",
            exampleKana = "てすとよういせいをたかめるため、いんたーふぇーすをかいしてそけつごうなせっけいにする。",
            exampleTranslation = "为了提升可测试性，通过接口实现松耦合设计。",
            logicBreakdown = "软件架构设计评审高频词，反义词是「密結合（みつけつごう，紧耦合）」。常与「依存関係（依赖关系）」「インターフェース分離」一起出现。",
            quiz = CardQuiz(
                question = "与「疎結合（松耦合）」相对、表示模块间高度强依赖的日语术语是？",
                options = listOf(
                    "密結合（みつけつごう）",
                    "再結合（さいけつごう）",
                    "単結合（たんけつごう）",
                ),
                correctIndex = 0,
                explanation = "松耦合为「疎結合」，紧耦合为「密結合」，是系统架构评审常见成对术语。",
            ),
        ),
        SeedSpec(
            id = "sample-card-15",
            dayOffset = -5,
            orderInDay = 1,
            isMastered = true,
            category = "障害報告・原因分析",
            targetTerm = "復旧する",
            kanaReading = "ふっきゅうする",
            meaningCn = "恢复正常（系统/服务故障恢复）",
            exampleSentence = "15時20分にサービスが正常に復旧したことを確認いたしました。",
            exampleKana = "じゅうごじにじゅっぷんにさーびすがせいじょうにふっきゅうしたことをかくにんいたしました。",
            exampleTranslation = "已确认服务于 15 点 20 分恢复正常运行。",
            logicBreakdown = "注意区分「復旧（系统恢复可用状态）」与「修正（修复代码 Bug）」。先「復旧（恢复服务）」再排查根因做「恒久修正」，是日本运维响应的核心顺序。",
            quiz = CardQuiz(
                question = "线上故障群里发「サービス復旧しました」，最准确的含义是？",
                options = listOf(
                    "服务已恢复正常可用状态",
                    "服务器即将开始维护停机",
                    "正在备份数据库文件",
                ),
                correctIndex = 0,
                explanation = "「復旧（ふっきゅう）」专指中断或异常的系统、网络、服务恢复正常运行。",
            ),
        ),

        // ==================== 6天前 (dayOffset = -6, 1张: 1已掌握) ====================
        SeedSpec(
            id = "sample-card-16",
            dayOffset = -6,
            orderInDay = 0,
            isMastered = true,
            category = "Teams 仕様確認",
            targetTerm = "承知いたしました",
            kanaReading = "しょうちいたしました",
            meaningCn = "明白了 / 好的，收到（标准职场敬语）",
            exampleSentence = "承知いたしました。本日17時までに修正版を共有いたします。",
            exampleKana = "しょうちいたしました。ほんじつじゅうしちじまでにしゅうせいばんをきょうゆういたします。",
            exampleTranslation = "明白，我会在今天 17 点之前共享修改后的版本。",
            logicBreakdown = "在 Teams 回复上司、日本 PM 或客户指示时的最安全敬语。注意不要对上司或客户说「了解しました」（偏平级或上对下），使用「承知いたしました」或「かしこまりました」更专业。",
            quiz = CardQuiz(
                question = "日本客户或上级在 Teams 布置了一项规格调整任务，最得体的回复是？",
                options = listOf(
                    "わかりましたよ",
                    "承知いたしました。対応いたします。",
                    "了解です！",
                ),
                correctIndex = 1,
                explanation = "对上司或外部客户使用「承知いたしました」是最标准得体的商务敬语表达。",
            ),
        ),
    )
}
