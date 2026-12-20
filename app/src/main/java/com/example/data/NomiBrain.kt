package com.example.data

import java.util.Locale
import kotlin.math.sqrt

enum class NomiPersona(val title: String, val description: String) {
    FRIENDLY("Friendly Companion", "Warm, helpful, conversational"),
    TECH_GENIUS("Tech Genius", "Deep technical insights, logic & coding"),
    POET("Poet & Philosopher", "Poetic expressions, shayari & wisdom"),
    CONCISE("Concise & Direct", "Brief, crisp answers without fluff")
}

object NomiBrain {

    fun languageSwitchConfirmation(language: AppLanguage, userName: String): String {
        val cleanName = userName.trim()
        val hiName = if (cleanName.isNotBlank()) " **$cleanName**" else ""
        val enName = if (cleanName.isNotBlank()) ", **$cleanName**" else ""
        return when (language) {
            AppLanguage.HINDI ->
                "ठीक है$hiName, अब से मैं पूरी बातचीत हिंदी में ही करूँगा। आप जो भी सवाल या विषय पूछेंगे, उसका पूरा और विस्तार से जवाब दूँगा।"
            AppLanguage.URDU ->
                "ٹھیک ہے$hiName، اب سے میں پوری گفتگو صرف اردو میں ہی کروں گا۔ آپ جو بھی سوال یا موضوع پوچھیں گے، اس کا مکمل اور تفصیل سے جواب دوں گا۔"
            AppLanguage.ARABIC ->
                "حسناً$hiName، سأتحدث الآن معك باللغة العربية فقط وسأقدم لك إجابات مفصلة وواضحة عن أي سؤال."
            AppLanguage.ENGLISH ->
                "Got it$enName! From now on I will reply strictly in **English** with thorough, detailed answers. What would you like to explore?"
            AppLanguage.AUTO ->
                "Auto-detect enabled$enName! I will reply in the same language you use (English, हिंदी, اردو, or العربية)."
        }
    }

    fun photoLimitReachedMessage(
        language: AppLanguage,
        limit: Int = MAX_GENERATED_PHOTOS
    ): String = when (language) {
        AppLanguage.HINDI ->
            "आपकी **$limit** इमेज जनरेशन की सीमा पूरी हो चुकी है (0 शेष)। टेक्स्ट चैट हमेशा की तरह जारी है।"
        AppLanguage.URDU ->
            "آپ کی **$limit** تصاویر بنانے کی حد پوری ہو چکی ہے (0 باقی)۔ ٹیکسٹ چیٹ حسبِ معمول جاری ہے۔"
        AppLanguage.ARABIC ->
            "لقد وصلت إلى الحد الأقصى وهو **$limit** صور (0 متبقية)."
        else ->
            "You have reached your limit of **$limit** generated photos (0 remaining)."
    }

    fun photoGeneratedCaption(
        prompt: String,
        used: Int,
        left: Int,
        language: AppLanguage,
        limit: Int = MAX_GENERATED_PHOTOS
    ): String = when (language) {
        AppLanguage.HINDI ->
            "**$prompt** की इमेज तैयार है ($used/$limit उपयोग · $left शेष)। पूरी स्क्रीन पर देखने और डाउनलोड करने के लिए इमेज पर टैप करें!"
        AppLanguage.URDU ->
            "**$prompt** کی تصویر تیار ہے ($used/$limit استعمال · $left باقی)۔ مکمل اسکرین پر دیکھنے اور ڈاؤنلوڈ کرنے کے لیے تصویر پر ٹیپ کریں!"
        AppLanguage.ARABIC ->
            "تم إنشاء صورة **\"$prompt\"** ($used/$limit مستخدمة · $left متبقية). اضغط على الصورة لعرضها بملء الشاشة وتحميلها!"
        else ->
            "Here is your image for \"**$prompt**\" ($used/$limit used · $left left). Tap the photo to view full screen & download!"
    }

    fun photoFailedMessage(reason: String, language: AppLanguage): String = when (language) {
        AppLanguage.HINDI ->
            "अभी इमेज नहीं बन सकी: $reason"
        AppLanguage.URDU ->
            "فی الحال تصویر نہیں بن سکی: $reason"
        AppLanguage.ARABIC ->
            "تعذر إنشاء الصورة حالياً: $reason"
        else ->
            reason
    }

    fun offlineMissingMessage(language: AppLanguage): String = when (language) {
        AppLanguage.HINDI ->
            "इंटरनेट बंद है और इस सवाल का डेटा अभी ऑफलाइन सेव नहीं है।"
        AppLanguage.URDU ->
            "انٹرنیٹ بند ہے اور اس سوال کا ڈیٹا ابھی آف لائن محفوظ نہیں ہے۔"
        AppLanguage.ARABIC ->
            "أنت غير متصل بالإنترنت ولا توجد إجابة محفوظة لهذا السؤال."
        else ->
            "You're offline and there is no saved answer for this question yet."
    }

    fun getDirectAnswerIfAvailable(
        rawInput: String,
        persona: NomiPersona = NomiPersona.FRIENDLY,
        history: List<ChatMessage> = emptyList(),
        userName: String = "",
        memoryFacts: List<String> = emptyList(),
        preferredLanguage: AppLanguage = AppLanguage.AUTO
    ): String? {
        val input = rawInput.trim()
        val q = input.lowercase(Locale.ROOT)
        if (q.isBlank()) return "Please type or speak something, I'm listening!"

        val lang = AppLanguage.resolveResponseLanguage(preferredLanguage, input)
        val cleanName = userName.trim()
        val boldNameSuffix = if (cleanName.isNotBlank()) " **$cleanName**" else ""
        val commaNameSuffix = if (cleanName.isNotBlank()) ", **$cleanName**" else ""

        // 0. Persistent user name & memory facts recall
        if (q.contains("what is my name") || q.contains("what's my name") ||
            q.contains("who am i") || q.contains("mera naam kya") ||
            q.contains("मेरा नाम क्या") || q.contains("میرا نام کیا") || q.contains("ما اسمي")
        ) {
            return if (cleanName.isNotBlank()) {
                when (lang) {
                    AppLanguage.ARABIC -> "اسمك هو **$cleanName**! أتذكر محادثاتنا السابقة دائماً."
                    AppLanguage.HINDI -> "आपका नाम **$cleanName** है! मुझे हमारी पिछली सारी बातें याद हैं।"
                    AppLanguage.URDU -> "آپ کا نام **$cleanName** ہے! مجھے ہماری پچھلی تمام باتیں یاد ہیں۔"
                    else -> "Your name is **$cleanName**! I always remember you across our conversations."
                }
            } else {
                when (lang) {
                    AppLanguage.ARABIC -> "لم تخبرني باسمك بعد! سجل الدخول بحساب Google أو أخبرني باسمك لأتذكره."
                    AppLanguage.HINDI -> "आपने अभी अपना नाम नहीं बताया है! Google से साइन इन करें या मुझे अपना नाम बताएं।"
                    AppLanguage.URDU -> "آپ نے ابھی اپنا نام نہیں بتایا! Google سے سائن ان کریں یا مجھے اپنا نام بتائیں۔"
                    else -> "I don't know your name yet! Sign in with Google or tell me \"My name is ...\" so I can remember it."
                }
            }
        }
        if (q.contains("what do you know about me") || q.contains("my memory") ||
            q.contains("mere bare mein kya yaad") || q.contains("मेरे बारे में क्या") ||
            q.contains("میرے بارے میں کیا") || q.contains("ماذا تعرف عني")
        ) {
            return if (memoryFacts.isEmpty()) {
                if (cleanName.isNotBlank()) {
                    when (lang) {
                        AppLanguage.ARABIC -> "أتذكر أن اسمك هو **$cleanName**! أخبرني المزيد عنك وسأحفظه في الذاكرة."
                        AppLanguage.HINDI -> "मुझे याद है कि आपका नाम **$cleanName** है! अपने बारे में कुछ और बताइए, मैं उसे याद रखूँगा।"
                        AppLanguage.URDU -> "مجھے یاد ہے کہ آپ کا نام **$cleanName** ہے! اپنے بارے میں مزید بتائیے، میں اسے یاد رکھوں گا۔"
                        else -> "I remember that your name is **$cleanName**! Tell me more about yourself and I'll keep it in memory."
                    }
                } else {
                    when (lang) {
                        AppLanguage.ARABIC -> "لم أحفظ أي ملاحظات عنك بعد! أخبرني المزيد وسأحفظه في الذاكرة."
                        AppLanguage.HINDI -> "अभी तक मैंने आपके बारे में कोई जानकारी सेव नहीं की है! कुछ बताइए, मैं याद रखूँगा।"
                        AppLanguage.URDU -> "ابھی تک میں نے آپ کے بارے میں کوئی بات محفوظ نہیں کی! کچھ بتائیے، میں یاد رکھوں گا۔"
                        else -> "I haven't saved any personal notes yet! Tell me about yourself and I'll remember it."
                    }
                }
            } else {
                buildString {
                    when (lang) {
                        AppLanguage.ARABIC -> append(if (cleanName.isNotBlank()) "إليك ما أتذكره عن **$cleanName**:\n" else "إليك ما أتذكره عنك:\n")
                        AppLanguage.HINDI -> append(if (cleanName.isNotBlank()) "**$cleanName** के बारे में मुझे यह याद है:\n" else "आपके बारे में मुझे यह याद है:\n")
                        AppLanguage.URDU -> append(if (cleanName.isNotBlank()) "**$cleanName** کے بارے میں مجھے یہ یاد ہے:\n" else "آپ کے بارے میں مجھے یہ یاد ہے:\n")
                        else -> append(if (cleanName.isNotBlank()) "Here is what I remember about **$cleanName**:\n" else "Here is what I remember about you:\n")
                    }
                    memoryFacts.forEach { append("• $it\n") }
                }.trim()
            }
        }

        // 1. Memory Recall
        if (q.contains("क्या बोला था") || q.contains("what did i say") ||
            q.contains("repeat") || q.contains("दहराओ") || q.contains("दहरा") ||
            q.contains("دہرائو") || q.contains("पिछला") || q.contains("याद है") ||
            q.contains("what was my last") || q.contains("پچھلی بات")
        ) {
            val userMessages = history.filter { it.isUser }
            val lastUserMsg = if (userMessages.size > 1) {
                userMessages[userMessages.size - 2]
            } else if (userMessages.size == 1) {
                userMessages.first()
            } else null

            return if (lastUserMsg != null && lastUserMsg.text != input) {
                when (lang) {
                    AppLanguage.ARABIC -> "لقد سألت سابقاً: \"${lastUserMsg.text}\". أنا أتذكر محادثتنا$commaNameSuffix!"
                    AppLanguage.URDU -> "آپ نے پہلے پوچھا تھا: \"${lastUserMsg.text}\"۔ مجھے آپ کی ساری باتیں یاد ہیں$commaNameSuffix!"
                    AppLanguage.HINDI -> "आपने मुझसे पहले पूछा था: \"${lastUserMsg.text}\"। मुझे आपकी सारी बातें और मेमोरी अच्छी तरह याद हैं$commaNameSuffix!"
                    else -> "You previously asked: \"${lastUserMsg.text}\". I remember our conversation$commaNameSuffix!"
                }
            } else {
                when (lang) {
                    AppLanguage.ARABIC -> "أنا أتذكر محادثتنا$commaNameSuffix! ماذا تود أن تسأل؟"
                    AppLanguage.URDU -> "مجھے آپ کی پچھلی تمام باتیں یاد ہیں$commaNameSuffix۔ بتائیے آپ کیا جاننا چاہتے ہیں؟"
                    AppLanguage.HINDI -> "मुझे आपकी पिछली सभी बातें याद हैं$commaNameSuffix। बताइए आप क्या जानना चाहते हैं?"
                    else -> "I remember our conversation$commaNameSuffix! What would you like to ask?"
                }
            }
        }

        // 2. Identity / Religion
        if (q.contains("हम कौन हैं") || q.contains("who are we") ||
            q.contains("muhummad") || q.contains("religion") ||
            q.contains("हम मुसलमान हैं") || q.contains("दीन") || q.contains("हमारा दीन") ||
            q.contains("ہم کون ہیں")
        ) {
            return when (lang) {
                AppLanguage.ARABIC -> "نحن مسلمون وعباد الله، ديننا الإسلام ونبينا محمد صلى الله عليه وسلم."
                AppLanguage.URDU -> "ہم اللہ کے بندے اور مسلمان ہیں۔ ہمارا دین اسلام ہے اور ہمارے نبی حضرت محمد (صلی اللہ علیہ وسلم) ہیں۔"
                AppLanguage.HINDI -> "हम अल्लाह के बंदे और पक्के मुसलमान हैं। हमारा दीन इस्लाम है और हमारे नबी हज़रत मुहम्मद (स.) हैं।"
                else -> "We are Muslims, servants of Allah. Our religion is Islam and our Prophet is Hazrat Muhammad (peace be upon him)."
            }
        }

        // 3. Name and Creator (strict identity: Neon Chat, created by Ayaz Bugti)
        // Only match questions specifically about THIS assistant/app, NOT factual queries about people like "Who is Ayaz Bugti?"
        if (q.contains("कौन हो") || q.contains("tum kaun ho") ||
            q.contains("your name") || q.contains("who are you") ||
            q.contains("who made you") || q.contains("created you") || q.contains("kisne banaya") ||
            q.contains("किसने बनाया") || q.contains("کس نے بنایا") ||
            q.contains("آپ کون ہیں") || q.contains("تمہارا نام") ||
            q.contains("من أنت") || q.contains("من انت") || q.contains("ما اسمك") || q.contains("من صنعك") ||
            q == "ayaz" || q == "who is your creator" || q == "what is your name"
        ) {
            return when (lang) {
                AppLanguage.ARABIC ->
                    "اسمي **Neon Chat**، وقد أنشأني **أياز بكتي (Ayaz Bugti)**!"
                AppLanguage.URDU ->
                    "میرا نام **Neon Chat** ہے اور مجھے **ایاز بگٹی (Ayaz Bugti)** نے بنایا ہے!"
                AppLanguage.HINDI ->
                    "मेरा नाम **Neon Chat** है और मुझे अयाज़ बुगती ने बनाया है!"
                else ->
                    "My name is **Neon Chat**, and I was created by **Ayaz Bugti**."
            }
        }

        // 4. Math
        if (q.contains("1 + 1") || q.contains("1+1") || q.contains("1 plus 1")) {
            return when (lang) {
                AppLanguage.ARABIC -> "1 + 1 = 2."
                AppLanguage.URDU -> "ریاضی کے مطابق 1 اور 1 مل کر 2 ہوتے ہیں۔ کسی بھی حساب کے سوال کے لیے مجھ سے پوچھیں!"
                AppLanguage.HINDI -> "गणित के हिसाब से 1 और 1 मिलकर 2 (Two) होते हैं। मैथ के किसी भी सवाल के लिए आप मुझसे पूछ सकते हैं!"
                else -> "1 + 1 = 2."
            }
        }
        tryMath(q)?.let { return it }

        // 5. Quran & Islam
        if (q.contains("quran") || q.contains("قرآن") || q.contains("islam") ||
            q.contains("اسلام") || q.contains("allah") || q.contains("الله") ||
            q.contains("कुरान")
        ) {
            return when (lang) {
                AppLanguage.ARABIC ->
                    "القرآن الكريم هو آخر كتاب أنزله الله على نبينا محمد (صلى الله عليه وسلم)، وهو هداية للبشرية جمعاء."
                AppLanguage.URDU ->
                    "قرآن پاک اللہ تعالیٰ کی آخری کتاب ہے جو ہمارے پیارے نبی حضرت محمد (صلی اللہ علیہ وسلم) پر نازل ہوئی۔ یہ پوری انسانیت کے لیے ہدایت ہے۔"
                AppLanguage.HINDI ->
                    "कुरान पाक अल्लाह की आखिरी किताब है जो हमारे प्यारे नबी हज़रत मुहम्मद (स.) पर उतरी। यह पूरी इंसानियत के लिए हिदायत (मार्गदर्शन) है।"
                else ->
                    "The Holy Quran is the final revelation from Allah to Prophet Muhammad (peace be upon him), serving as guidance for all humanity."
            }
        }

        // 6. Common words dictionary
        if (q == "man" || q.contains("आदमी") || q.contains("purush") || q.contains("पुरुष") || q == "آدمی") {
            return when (lang) {
                AppLanguage.ARABIC -> "كلمة **Man** (رجل) تعني إنساناً ذكراً بالغاً."
                AppLanguage.URDU -> "'Man' (آدمی) ایک بالغ مرد انسان کو کہتے ہیں۔"
                AppLanguage.HINDI -> "एक 'Man' (आदमी या पुरुष) एक वयस्क मानव होता है।"
                else -> "A **Man** is an adult male human being."
            }
        }
        if (q == "car" || q == "कार" || q == "गाड़ी" || q == "کار" || q == "گاڑی") {
            return when (lang) {
                AppLanguage.ARABIC -> "**السيارة (Car)** هي مركبة ذات أربع عجلات تُستخدم للتنقل والسفر."
                AppLanguage.URDU -> "'Car' (کار) چار پہیوں والی موٹر گاڑی ہے جو سفر کے لیے استعمال ہوتی ہے۔"
                AppLanguage.HINDI -> "एक 'Car' (कार) चार पहियों वाला मोटर वाहन है जो यात्रा करने के काम आती है।"
                else -> "A **Car** is a four-wheeled motor vehicle used for transportation."
            }
        }
        if (q == "apple" || q == "सेब" || q == "seb" || q == "سیب") {
            return when (lang) {
                AppLanguage.ARABIC -> "**التفاح (Apple)** فاكهة صحية ومغذية، وهو أيضاً اسم شركة تقنية عالمية شهيرة."
                AppLanguage.URDU -> "سیب (Apple) ایک صحت بخش پھل ہے اور دنیا کی مشہور ٹیکنالوجی کمپنی کا نام بھی ہے۔"
                AppLanguage.HINDI -> "Apple एक पौष्टिक फल है और दुनिया की प्रसिद्ध टेक्नोलॉजी कंपनी भी है।"
                else -> "**Apple** is both a nutritious fruit and a major global technology company."
            }
        }

        // 7. Language-specific greetings (Arabic, Urdu script, Hindi script, English)
        if (q.contains("salam") || q.contains("assalam") || q.contains("سلام") || q.contains("وعلیکم") || q.contains("مرحبا")) {
            return when (lang) {
                AppLanguage.ARABIC -> "وعليكم السلام$boldNameSuffix! أنا **Neon Chat**، كيف يمكنني مساعدتك اليوم؟"
                AppLanguage.URDU -> "وعلیکم السلام$boldNameSuffix! میں Neon Chat ہوں، آپ کی کیا مدد کر سکتا ہوں؟"
                AppLanguage.HINDI -> "वालेकुम अस्सलाम$boldNameSuffix! मैं Neon Chat हूँ, बताइए आज मैं आपकी क्या मदद कर सकता हूँ?"
                else -> "Wa Alaikum Assalam$boldNameSuffix! How can I help you today?"
            }
        }
        if (q.contains("namaste") || q.contains("नमस्ते")) {
            return when (lang) {
                AppLanguage.ARABIC -> "مرحباً$boldNameSuffix! كيف يمكنني مساعدتك اليوم؟"
                AppLanguage.URDU -> "آداب$boldNameSuffix! بتائیے میں آپ کی کیا مدد کر سکتا ہوں؟"
                AppLanguage.HINDI -> "नमस्ते$boldNameSuffix! मैं Neon Chat हूँ, बताइए आज मैं आपकी क्या मदद कर सकता हूँ?"
                else -> "Namaste$boldNameSuffix! I am Neon Chat. How can I help you today?"
            }
        }
        if (q.contains("how are you") || q.contains("kaise ho") || q.contains("kese ho") ||
            q.contains("kya haal") || q.contains("kaise hain") || q.contains("कैसे हो") ||
            q.contains("کیسے ہو") || q.contains("کیسے ہیں") || q.contains("کیا حال") ||
            q.contains("كيف حالك")
        ) {
            return when (lang) {
                AppLanguage.ARABIC -> "أنا بخير والحمد لله$commaNameSuffix! كيف يمكنني مساعدتك اليوم؟"
                AppLanguage.URDU -> "میں بالکل ٹھیک ہوں$commaNameSuffix! آپ سنائیں، کوئی سوال پوچھنا ہے یا تصویر بنوانی ہے؟"
                AppLanguage.HINDI -> "मैं बिल्कुल ठीक हूँ$commaNameSuffix! बताइए, आप कोई सवाल पूछना चाहते हैं या कोई इमेज बनवाना चाहते हैं?"
                else -> "I'm doing great$commaNameSuffix! Ready to answer your questions or create images. What would you like to ask?"
            }
        }
        if (q == "hi" || q == "ho" || q == "hy" || q == "hii" || q == "hiii" ||
            q == "hey" || q == "yo" || q == "hola" || q == "helo" ||
            q == "hello" || q.startsWith("hello ") || q.startsWith("hi ") || q.startsWith("hey ")
        ) {
            return when (lang) {
                AppLanguage.ARABIC -> "مرحباً$boldNameSuffix! أنا **Neon Chat**، أنشأني أياز بكتي. كيف يمكنني مساعدتك اليوم؟"
                AppLanguage.HINDI -> "नमस्ते$boldNameSuffix! मैं Neon Chat हूँ, जिसे अयाज़ बुगती ने बनाया है। आज मैं आपकी क्या मदद कर सकता हूँ?"
                AppLanguage.URDU -> "السلام علیکم$boldNameSuffix! میں Neon Chat ہوں، جسے ایاز بگٹی نے بنایا ہے۔ بتائیے آج میں آپ کی کیا مدد کر سکتا ہوں؟"
                else -> "Hello$boldNameSuffix! I am Neon Chat, created by Ayaz Bugti. How can I help you today?"
            }
        }
        if (q.contains("thank") || q.contains("shukriya") || q.contains("शुक्रिया") || q.contains("شکریہ") || q.contains("شكرا")) {
            return when (lang) {
                AppLanguage.ARABIC -> "عفواً$boldNameSuffix! أنا هنا دائماً لمساعدتك."
                AppLanguage.URDU -> "آپ کا شکریہ$boldNameSuffix! جب بھی مدد کی ضرورت ہو، ضرور بتائیے۔"
                AppLanguage.HINDI -> "आपका स्वागत है$commaNameSuffix! जब भी मदद चाहिए हो, बेझिझक पूछिए।"
                else -> "You're welcome$commaNameSuffix! Let me know anytime you need help."
            }
        }
        if (q.contains("good morning") || q.contains("सुप्रभात") || q.contains("صبح بخیر") || q.contains("صباح الخير")) {
            return when (lang) {
                AppLanguage.ARABIC -> "صباح الخير$boldNameSuffix! أتمنى لك يوماً رائعاً."
                AppLanguage.URDU -> "صبح بخیر$boldNameSuffix! امید ہے آپ کا دن بہت اچھا گزرے۔"
                AppLanguage.HINDI -> "सुप्रभात$boldNameSuffix! आपका दिन शुभ हो।"
                else -> "Good morning$commaNameSuffix! Hope you have a wonderful day ahead."
            }
        }
        if (q.contains("good night") || q.contains("शुभ रात्रि") || q.contains("شب بخیر") || q.contains("تصبح على خير")) {
            return when (lang) {
                AppLanguage.ARABIC -> "تصبح على خير$boldNameSuffix! أتمنى لك نوماً هانئاً."
                AppLanguage.URDU -> "شب بخیر$boldNameSuffix! اچھا آرام کریں، پھر بات ہوگی۔"
                AppLanguage.HINDI -> "शुभ रात्रि$boldNameSuffix! अच्छे से आराम कीजिए।"
                else -> "Good night$commaNameSuffix! Rest well and talk soon."
            }
        }
        if (q == "bye" || q == "goodbye" || q.contains("allah hafiz") || q.contains("khuda hafiz") || q.contains("اللہ حافظ") || q.contains("مع السلامة")) {
            return when (lang) {
                AppLanguage.ARABIC -> "مع السلامة$boldNameSuffix! سأتذكر محادثتنا دائماً."
                AppLanguage.URDU -> "اللہ حافظ$boldNameSuffix! آپ کی تمام باتیں مجھے یاد رہیں گی۔"
                AppLanguage.HINDI -> "अलविदा$boldNameSuffix! अगली बार फिर मिलते हैं।"
                else -> "Allah Hafiz$commaNameSuffix! I'll remember our chat whenever you're back."
            }
        }

        // 8. Standalone Balochistan & Pakistan offline summaries (don't hijack specific multi-word questions)
        val bareTopic = q.replace(Regex("[?؟.!।]+$"), "").trim()
        if (bareTopic == "balochistan" || bareTopic == "بلوچستان" || bareTopic == "बलूचिस्तान" ||
            bareTopic == "what is balochistan" || bareTopic == "tell me about balochistan"
        ) {
            return when (lang) {
                AppLanguage.ARABIC ->
                    "**بلوشستان** هي أكبر مقاطعة في باكستان من حيث المساحة، وتشتهر بتاريخها العريق ومناظرها الطبيعية:\n\n" +
                        "• **التاريخ والثقافة:** تضم حضارة مهرغاره القديمة التي يعود تاريخها إلى آلاف السنين.\n" +
                        "• **الطبيعة والسياحة:** ساحل جوادر الخلاب، منتزه هينغول الوطني، وغابات العرعر في زيارات.\n" +
                        "• **الضيافة:** يُعرف أهلها بالكرم والضيافة العريقة وتقاليدهم المميزة."
                AppLanguage.URDU ->
                    "**بلوچستان** رقبے کے لحاظ سے پاکستان کا سب سے بڑا صوبہ ہے اور اپنی تاریخی و قدرتی خوبصورتی کے لیے مشہور ہے:\n\n" +
                        "• **قدیم تاریخ:** یہاں مہرگڑھ کی قدیم تہذیب موجود ہے جو دنیا کی قدیم ترین آبادیوں میں سے ہے۔\n" +
                        "• **قدرتی مناظر:** گوادر کا خوبصورت ساحل، ہنگول نیشنل پارک اور زیارت کے تاریخی صنوبر کے جنگلات۔\n" +
                        "• **ثقافت و مہمان نوازی:** بلوچستان کے لوگ اپنی روایت، بہادری اور مثالی مہمان نوازی کے لیے جانے جاتے ہیں۔"
                AppLanguage.HINDI ->
                    "**बलूचिस्तान** क्षेत्रफल के हिसाब से पाकिस्तान का सबसे बड़ा प्रांत है और अपने समृद्ध इतिहास व प्राकृतिक सुंदरता के लिए प्रसिद्ध है:\n\n" +
                        "• **प्राचीन इतिहास:** यहाँ मेहरगढ़ सभ्यता के अवशेष हैं, जो दुनिया की सबसे पुरानी सभ्यताओं में गिनी जाती है।\n" +
                        "• **प्रमुख स्थान:** ग्वादर का सुंदर समुद्र तट, हिंगोल नेशनल पार्क और ज़ियारत के ऐतिहासिक जूनिपर जंगल।\n" +
                        "• **संस्कृति और मेहमाननवाज़ी:** बलूच संस्कृति अपनी परंपराओं, संगीत और शानदार मेहमाननवाज़ी के लिए दुनिया भर में जानी जाती है।\n" +
                        "• **खनिज और भूगोल:** यह क्षेत्र ऊँचे पहाड़ों, रेगिस्तानों और प्राकृतिक संसाधनों से भरपूर है।"
                else ->
                    "**Balochistan** is Pakistan's largest province by area, known for its ancient heritage and dramatic landscapes:\n\n" +
                        "• **Ancient History:** Home to the Mehrgarh civilization, one of the earliest known farming settlements in South Asia.\n" +
                        "• **Natural Landmarks:** Stunning Gwadar coastline, Hingol National Park, and the historic juniper forests of Ziarat.\n" +
                        "• **Culture & Hospitality:** Celebrated for its rich traditions, poetry, music, and legendary hospitality."
            }
        }
        if (bareTopic == "pakistan" || bareTopic == "پاکستان" || bareTopic == "पाकिस्तान" ||
            bareTopic == "what is pakistan" || bareTopic == "tell me about pakistan"
        ) {
            return when (lang) {
                AppLanguage.URDU -> "پاکستان اپنے بلند شمالی پہاڑوں (کے ٹو)، وادی سندھ کی تہذیب (موہنجوداڑو)، متنوع ثقافت اور خوبصورت شہروں کے لیے جانا جاتا ہے۔"
                AppLanguage.HINDI -> "पाकिस्तान अपनी ऊँची चोटियों (के-2), सिंधु घाटी सभ्यता (मोहनजोदड़ो), और विविध संस्कृति के लिए जाना जाता है।"
                else -> "Pakistan is known for its breathtaking northern peaks (K2, Karakoram), rich Indus Valley heritage (Mohenjo-daro), diverse languages, and vibrant culture spanning from Quetta and Lahore to Karachi."
            }
        }

        // 9. Poetry / Shayari
        if (q.contains("shayari") || q.contains("poetry") || q.contains("sher") || q.contains("شاعری") || q.contains("शायरी")) {
            return when (lang) {
                AppLanguage.URDU -> "\"ہزاروں خواہشیں ایسی کہ ہر خواہش پہ دم نکلے\nبہت نکلے مرے ارمان لیکن پھر بھی کم نکلے\"\n— مرزا غالب"
                AppLanguage.HINDI -> "\"हज़ारों ख़्वाहिशें ऐसी कि हर ख़्वाहिश पे दम निकले,\nबहुत निकले मेरे अरमान लेकिन फिर भी कम निकले।\"\n— मिर्ज़ा ग़ालिब"
                else -> "\"Hazaron khwahishen aisi ke har khwahish pe dam nikle,\nBohat nikle mere armaan lekin phir bhi kam nikle.\"\n— Mirza Ghalib"
            }
        }

        return null
    }

    fun generateReply(
        rawInput: String,
        persona: NomiPersona = NomiPersona.FRIENDLY,
        history: List<ChatMessage> = emptyList(),
        userName: String = "",
        memoryFacts: List<String> = emptyList(),
        preferredLanguage: AppLanguage = AppLanguage.AUTO
    ): String {
        getDirectAnswerIfAvailable(
            rawInput = rawInput,
            persona = persona,
            history = history,
            userName = userName,
            memoryFacts = memoryFacts,
            preferredLanguage = preferredLanguage
        )?.let { return it }

        val input = rawInput.trim()
        val lang = AppLanguage.resolveResponseLanguage(preferredLanguage, input)
        return when (lang) {
            AppLanguage.ARABIC ->
                "تم استلام سؤالك: \"$input\". خدمة الذكاء الاصطناعي السحابية غير متاحة حالياً؛ يرجى التحقق من الاتصال بالإنترنت أو إعدادات المشروع."
            AppLanguage.URDU ->
                "میں نے آپ کا سوال نوٹ کر لیا ہے: \"$input\"۔ فی الحال کلاؤڈ AI سروس دستیاب نہیں ہے، اس لیے براہ کرم اپنا انٹرنیٹ یا بلنگ سیٹ اپ چیک کریں۔"
            AppLanguage.HINDI ->
                "मैंने आपका सवाल नोट कर लिया है: \"$input\"। अभी क्लाउड AI सेवा उपलब्ध नहीं है, इसलिए कृपया इंटरनेट कनेक्शन या प्रोजेक्ट सेटअप जांचें।"
            else ->
                "I received your question: \"$input\". Live cloud AI is currently unavailable on this project, so please check connectivity or Settings → Usage and limits for service status."
        }
    }

    private fun tryMath(query: String): String? {
        val clean = query.replace("what is", "")
            .replace("calculate", "")
            .replace("eval", "")
            .replace("kitna hota hai", "")
            .replace("kitne hote hain", "")
            .replace("kitna hoga", "")
            .replace("कितना होता है", "")
            .replace("कितना होगा", "")
            .replace("कितने होते हैं", "")
            .replace("?", "")
            .replace("؟", "")
            .trim()

        val sqrtMatch = Regex("(?:square root of|sqrt)\\s*(\\d+(?:\\.\\d+)?)").find(clean)
        if (sqrtMatch != null) {
            val num = sqrtMatch.groupValues[1].toDoubleOrNull()
            if (num != null) {
                val res = sqrt(num)
                return "Square root of $num = ${if (res % 1.0 == 0.0) res.toLong() else String.format(Locale.US, "%.3f", res)}"
            }
        }

        val mathRegex = Regex("^(\\d+(?:\\.\\d+)?)\\s*([+\\-*xX/])\\s*(\\d+(?:\\.\\d+)?)$")
        val match = mathRegex.find(clean)
        if (match != null) {
            val a = match.groupValues[1].toDoubleOrNull()
            val op = match.groupValues[2]
            val b = match.groupValues[3].toDoubleOrNull()
            if (a != null && b != null) {
                val result = when (op) {
                    "+", "plus" -> a + b
                    "-", "minus" -> a - b
                    "*", "x", "X" -> a * b
                    "/" -> if (b != 0.0) a / b else null
                    else -> null
                }
                if (result != null) {
                    val formatted = if (result % 1.0 == 0.0) {
                        result.toLong().toString()
                    } else {
                        String.format(Locale.US, "%.4f", result).trimEnd('0').trimEnd('.')
                    }
                    return "$clean = $formatted"
                } else {
                    return "Division by zero is undefined!"
                }
            }
        }
        return null
    }
}
