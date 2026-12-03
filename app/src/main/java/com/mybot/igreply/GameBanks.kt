package com.mybot.igreply

/** Question banks. Plain data, easy to extend. */
object GameBanks {
    /** qAr, aAr, choicesAr, qEn, aEn, choicesEn */
    val trivia: List<Array<String>> = listOf(
        arrayOf("ما عاصمة اليابان؟", "طوكيو", "طوكيو | بكين | سيول | بانكوك", "What is the capital of Japan?", "Tokyo", "Tokyo | Beijing | Seoul | Bangkok"),
        arrayOf("كم عدد قارات العالم؟", "7", "5 | 6 | 7 | 8", "How many continents are there?", "7", "5 | 6 | 7 | 8"),
        arrayOf("ما أكبر كوكب في المجموعة الشمسية؟", "المشتري", "الأرض | زحل | المشتري | المريخ", "Which is the largest planet?", "Jupiter", "Earth | Saturn | Jupiter | Mars"),
        arrayOf("ما ناتج 9 × 8؟", "72", "64 | 72 | 81 | 98", "What is 9 x 8?", "72", "64 | 72 | 81 | 98"),
        arrayOf("ما الحيوان المعروف بسفينة الصحراء؟", "الجمل", "الحصان | الجمل | الفيل | الغزال", "Which animal is the ship of the desert?", "Camel", "Horse | Camel | Elephant | Deer"),
        arrayOf("ما الكوكب الأحمر؟", "المريخ", "الزهرة | المريخ | عطارد | نبتون", "Which planet is red?", "Mars", "Venus | Mars | Mercury | Neptune"),
        arrayOf("ما أطول نهر في العالم؟", "النيل", "النيل | الأمازون | الراين | الدانوب", "Which is the longest river in the world?", "Nile", "Nile | Amazon | Rhine | Danube"),
        arrayOf("كم عدد ألوان قوس قزح؟", "7", "5 | 6 | 7 | 8", "How many colors in a rainbow?", "7", "5 | 6 | 7 | 8"),
        arrayOf("ما أكبر محيط؟", "الهادئ", "الأطلسي | الهادئ | الهندي | المتجمد", "Which is the largest ocean?", "Pacific", "Atlantic | Pacific | Indian | Arctic"),
        arrayOf("ما لغة البرمجة التي تحمل اسم جزيرة؟", "جافا", "بايثون | جافا | روبي | سويفت", "Which programming language is named after an island?", "Java", "Python | Java | Ruby | Swift"),
        arrayOf("كم دقيقة في الساعة؟", "60", "30 | 60 | 90 | 100", "How many minutes in an hour?", "60", "30 | 60 | 90 | 100"),
        arrayOf("ما الغاز الذي نتنفسه ليبقينا أحياء؟", "الأكسجين", "الأكسجين | الهيدروجين | النيتروجين | الهليوم", "Which gas do we need to breathe?", "Oxygen", "Oxygen | Hydrogen | Nitrogen | Helium"),
        arrayOf("ما أسرع حيوان بري؟", "الفهد", "الأسد | الفهد | الحصان | النمر", "What is the fastest land animal?", "Cheetah", "Lion | Cheetah | Horse | Tiger"),
        arrayOf("كم لاعبًا في فريق كرة القدم داخل الملعب؟", "11", "9 | 10 | 11 | 12", "How many players per football team on the pitch?", "11", "9 | 10 | 11 | 12"),
        arrayOf("ما عاصمة فرنسا؟", "باريس", "ليون | باريس | نيس | مرسيليا", "What is the capital of France?", "Paris", "Lyon | Paris | Nice | Marseille"),
        arrayOf("أي كوكب له حلقات مشهورة؟", "زحل", "زحل | المريخ | الأرض | عطارد", "Which planet has famous rings?", "Saturn", "Saturn | Mars | Earth | Mercury"),
        arrayOf("كم يساوي 15 + 27؟", "42", "40 | 41 | 42 | 43", "What is 15 + 27?", "42", "40 | 41 | 42 | 43"),
        arrayOf("ما لون الزمرد؟", "أخضر", "أحمر | أخضر | أزرق | أصفر", "What color is an emerald?", "Green", "Red | Green | Blue | Yellow"),
        arrayOf("من رسم الموناليزا؟", "ليوناردو دافنشي", "بيكاسو | ليوناردو دافنشي | فان جوخ | ميكل أنجلو", "Who painted the Mona Lisa?", "Leonardo da Vinci", "Picasso | Leonardo da Vinci | Van Gogh | Michelangelo"),
        arrayOf("ما عدد أيام السنة الكبيسة؟", "366", "364 | 365 | 366 | 367", "How many days in a leap year?", "366", "364 | 365 | 366 | 367"),
        arrayOf("ما أصغر كوكب في المجموعة الشمسية؟", "عطارد", "عطارد | المريخ | الزهرة | نبتون", "What is the smallest planet?", "Mercury", "Mercury | Mars | Venus | Neptune"),
        arrayOf("ما عاصمة مصر؟", "القاهرة", "الإسكندرية | القاهرة | أسوان | الجيزة", "What is the capital of Egypt?", "Cairo", "Alexandria | Cairo | Aswan | Giza"),
        arrayOf("ما الحيوان الذي يعطينا الصوف؟", "الخروف", "البقرة | الخروف | الدجاجة | الحصان", "Which animal gives us wool?", "Sheep", "Cow | Sheep | Chicken | Horse"),
        arrayOf("كم عدد أضلاع المسدس؟", "6", "5 | 6 | 7 | 8", "How many sides does a hexagon have?", "6", "5 | 6 | 7 | 8"),
        arrayOf("ما درجة غليان الماء بالمئوية؟", "100", "90 | 100 | 110 | 120", "At what Celsius temperature does water boil?", "100", "90 | 100 | 110 | 120")
    )

    /** qAr, qEn, answerAr, answerEn */
    val riddles: List<Array<String>> = listOf(
        arrayOf("أنا خفيف كالريشة لكن أقوى رجل ما يقدر يحملني دقيقة. إيه أنا؟", "I am light as a feather yet the strongest man cannot hold me for a minute. What am I?", "النفس", "breath"),
        arrayOf("كل ما زاد حجمه قلّ ما تشوفه. إيه هو؟", "The more of it there is, the less you see. What is it?", "الظلام", "darkness"),
        arrayOf("حاجة بتتبلل وهي بتنشف. إيه هي؟", "What gets wetter the more it dries?", "المنشفة", "towel"),
        arrayOf("ليها عين واحدة وبتشوف كل حاجة. إيه هي؟", "I have one eye but cannot see. What am I?", "الإبرة", "needle"),
        arrayOf("بتروح وبترجع وملهاش رجلين. إيه هي؟", "What goes up but never comes down?", "العمر", "age"),
        arrayOf("حاجة بتتكسر لو قلت اسمها. إيه هي؟", "What breaks when you say its name?", "الصمت", "silence")
    )

    /** ar, en, capitalAr, capitalEn */
    val caps: List<Array<String>> = listOf(
        arrayOf("الأردن", "Jordan", "عمان", "Amman"), arrayOf("لبنان", "Lebanon", "بيروت", "Beirut"),
        arrayOf("العراق", "Iraq", "بغداد", "Baghdad"), arrayOf("سوريا", "Syria", "دمشق", "Damascus"),
        arrayOf("تونس", "Tunisia", "تونس", "Tunis"), arrayOf("الجزائر", "Algeria", "الجزائر", "Algiers"),
        arrayOf("السودان", "Sudan", "الخرطوم", "Khartoum"), arrayOf("قطر", "Qatar", "الدوحة", "Doha"),
        arrayOf("الكويت", "Kuwait", "الكويت", "Kuwait City"), arrayOf("بريطانيا", "United Kingdom", "لندن", "London"),
        arrayOf("روسيا", "Russia", "موسكو", "Moscow"), arrayOf("الصين", "China", "بكين", "Beijing"),
        arrayOf("الهند", "India", "نيودلهي", "New Delhi"), arrayOf("أستراليا", "Australia", "كانبرا", "Canberra"),
        arrayOf("الأرجنتين", "Argentina", "بوينس آيرس", "Buenos Aires"), arrayOf("اليونان", "Greece", "أثينا", "Athens"),
        arrayOf("البرتغال", "Portugal", "لشبونة", "Lisbon"), arrayOf("هولندا", "Netherlands", "أمستردام", "Amsterdam")
    )

    val words = listOf("طاولة", "نافذة", "مطبخ", "شاطئ", "صحراء", "جبل", "نهر", "مطار", "قطار", "ثلج", "شتاء", "هدية", "بالون", "كاميرا", "لوحة",
        "chocolate", "rainbow", "keyboard", "airplane", "mountain", "dolphin", "christmas")

    val truths = listOf(
        "إيه أكتر رسالة ندمت إنك بعتها؟|Which message do you regret sending most?",
        "لو ينفع تغير حاجة واحدة في نفسك إيه هي؟|If you could change one thing about yourself, what?",
        "إيه أكتر حاجة بتضحكك؟|What makes you laugh the most?",
        "مين آخر شخص بكيت بسببه؟|Who did you last cry about?",
        "إيه أغرب حلم شفته؟|What is the strangest dream you had?",
        "إيه عادة وحشة عندك؟|What is a bad habit you have?")
    val dares = listOf(
        "ابعت صورة لأقرب حاجة ليك دلوقتي.|Send a picture of the closest object to you.",
        "اكتب رسالة كلها إيموجي.|Write a message using only emojis.",
        "قول 3 حاجات بتحبها في الشخص اللي قبلك.|Say 3 things you like about the previous player.",
        "ابعت تسجيل صوتي بتغني فيه.|Send a voice note singing.",
        "اعمل تحدي كتابة اسمك بالعكس.|Write your name backwards.",
        "اكتب جملة من غير حرف الألف.|Write a sentence without the letter e.")
    val wyrs = listOf(
        "تفضل ثلج في كل مكان ولا رمل في كل مكان؟|Snow everywhere or sand everywhere?",
        "تفضل تعرف كل اللغات ولا تعزف كل الآلات؟|Know every language or play every instrument?",
        "تفضل تنام 4 ساعات بس وتحس بنشاط ولا 12 ساعة؟|Sleep 4 hours and feel great or 12 hours?",
        "تفضل بلا موبايل شهر ولا بلا أكل مفضل شهر؟|No phone for a month or no favorite food for a month?",
        "تفضل هدية كبيرة مرة ولا هدايا صغيرة كل يوم؟|One big gift or small gifts every day?",
        "تفضل تعيش في الفضاء ولا تحت البحر؟|Live in space or under the sea?")
    val jokes = listOf(
        "ليه الثلج ما بيروحش المدرسة؟ عشان بيدوب من الامتحانات ❄️|Why did the snowman go to school? To get a little frosty smarter ❄️",
        "قال له: إنت ذكي أوي. قاله: لأ، دي بس إضاءة الأوضة 💡|He said: you are so smart. He said: no, it is just the room lighting 💡",
        "المبرمج بيحب الطبيعة عشان فيها كتير من الـ bugs 🐛|A programmer loves nature because it has lots of bugs 🐛",
        "ليه الكتاب زعلان؟ عشان عنده مشاكل كتير 📖|Why was the math book sad? It had too many problems 📖")
    val facts = listOf(
        "قلب الجمبري في راسه 🦐|A shrimp's heart is in its head 🦐",
        "القمر بيبعد عن الأرض حوالي 3.8 سم كل سنة 🌙|The Moon moves away from Earth about 3.8 cm every year 🌙",
        "النمل ما بينامش زي البشر 🐜|Ants do not sleep like humans 🐜",
        "الماء الساخن ممكن يتجمد أسرع من البارد أحيانًا 🧊|Hot water can sometimes freeze faster than cold 🧊",
        "الزرافة ملهاش أحبال صوتية تقريبًا 🦒|Giraffes have almost no vocal cords 🦒",
        "فيه نجوم أكتر في الكون من حبات الرمل على الأرض ✨|There are more stars than grains of sand on Earth ✨")
}
