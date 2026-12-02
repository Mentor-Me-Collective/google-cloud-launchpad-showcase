import { router } from 'expo-router';
import {
  Image,
  Linking,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  View,
  useWindowDimensions,
} from 'react-native';

const BLUE = '#1764E8';
const NAVY = '#10213E';
const MUTED = '#52647C';

const APK =
  'https://expo.dev/artifacts/eas/-hZjFNT_jJluGWwpOfZ4hYDqV72gs8L0Qn9a9-9SvV0.apk';

const GITHUB =
  'https://github.com/LearnLite-Cloud-Build/LearnLite';

const MMC =
  'https://github.com/Mentor-Me-Collective/google-cloud-launchpad-showcase/pull/3';

const API =
  'https://learnlite-api-staging-2b3f7uky3q-bq.a.run.app/docs';

const features = [
  {
    number: '01',
    title: 'Learn beyond connectivity',
    body: 'Download learning modules on supported devices and continue studying when internet connectivity is limited.',
  },
  {
    number: '02',
    title: 'Make learning interactive',
    body: 'Explore engaging lessons, quizzes and activities designed to turn knowledge into understanding.',
  },
  {
    number: '03',
    title: 'Celebrate every achievement',
    body: 'Earn XP, maintain learning streaks and track your educational progress.',
  },
  {
    number: '04',
    title: 'Empower educators',
    body: 'Manage digital classrooms, organize learning modules and assign educational activities.',
  },
  {
    number: '05',
    title: 'Create with AI',
    body: 'Our backend combines Gemini-powered content generation with structured educational workflows.',
  },
  {
    number: '06',
    title: 'Build trust in knowledge',
    body: 'NVIDIA Nemotron supports claim verification, with educators retaining control over content approval.',
  },
];

const screenshots = [
  {
    title: 'Welcome to LearnLite',
    image: require('../../assets/landing/01-login.png'),
  },
  {
    title: 'Student dashboard',
    image: require('../../assets/landing/02-student-dashboard.png'),
  },
  {
    title: 'Learning modules',
    image: require('../../assets/landing/03-learning-modules.png'),
  },
  {
    title: 'Interactive activities',
    image: require('../../assets/landing/04-interactive-activity.png'),
  },
  {
    title: 'Celebrate progress',
    image: require('../../assets/landing/05-lesson-completion.png'),
  },
  {
    title: 'Offline learning',
    image: require('../../assets/landing/06-offline-modules.png'),
  },
  {
    title: 'Teacher dashboard',
    image: require('../../assets/landing/07-teacher-dashboard.png'),
  },
  {
    title: 'Classroom assignments',
    image: require('../../assets/landing/08-assign-module.png'),
  },
];

const team = [
  {
    initials: 'EN',
    name: 'Elvis Ncube',
    role: 'Backend & Cloud Engineering',
  },
  {
    initials: 'HO',
    name: 'Harold Ormeño Meneses',
    role: 'Frontend & Mobile Engineering',
  },
  {
    initials: 'AL',
    name: 'Aashma Lama',
    role: 'Project Leadership & Security',
  },
  {
    initials: 'RT',
    name: 'Reshma Thomas',
    role: 'AI & Educational Content',
  },
  {
    initials: 'EL',
    name: 'Ernest Lukheli',
    role: 'Quality Assurance & Testing',
  },
];

function Button({
  label,
  onPress,
  secondary = false,
}: {
  label: string;
  onPress: () => void;
  secondary?: boolean;
}) {
  return (
    <Pressable
      accessibilityRole="button"
      onPress={onPress}
      style={({ pressed }) => [
        styles.button,
        secondary && styles.secondaryButton,
        pressed && { opacity: 0.8 },
      ]}
    >
      <Text
        style={[
          styles.buttonText,
          secondary && { color: NAVY },
        ]}
      >
        {label}
      </Text>
    </Pressable>
  );
}

function SectionHeading({
  eyebrow,
  title,
  body,
}: {
  eyebrow: string;
  title: string;
  body: string;
}) {
  return (
    <View style={styles.sectionHeading}>
      <Text style={styles.eyebrow}>{eyebrow}</Text>
      <Text style={styles.sectionTitle}>{title}</Text>
      <Text style={styles.sectionBody}>{body}</Text>
    </View>
  );
}

export default function PublicLanding() {
  const { width } = useWindowDimensions();

  const desktop = width >= 900;
  const tablet = width >= 600;

  const contentWidth =
    Math.max(280, Math.min(width - 40, 1200));

  const columns = desktop ? 3 : tablet ? 2 : 1;

  const cardWidth =
    (contentWidth - (columns - 1) * 18) / columns;

  const screenColumns = desktop ? 4 : 2;

  const screenWidth =
    (contentWidth - (screenColumns - 1) * 16) /
    screenColumns;

  const open = (url: string) => {
    void Linking.openURL(url);
  };

  return (
    <ScrollView
      style={styles.page}
      contentContainerStyle={{ alignItems: 'center' }}
    >
      <View style={[styles.container, { width: contentWidth }]}>

        {/* NAVIGATION */}

        <View style={styles.nav}>
          <View style={styles.brand}>
            <Image
              source={require('../../assets/images/icon.png')}
              style={styles.logo}
            />
            <Text style={styles.brandName}>LearnLite</Text>
          </View>

          <Button
            label="Sign in"
            onPress={() => router.push('/login')}
          />
        </View>

        {/* HERO */}

        <View
          style={[
            styles.hero,
            {
              flexDirection: desktop ? 'row' : 'column',
              padding: desktop ? 48 : 24,
            },
          ]}
        >
          <View style={{ flex: 1, gap: 20 }}>
            <Text style={styles.eyebrow}>
              EDUCATION WITHOUT BARRIERS
            </Text>

            <Text
              style={[
                styles.heroTitle,
                { fontSize: desktop ? 64 : 43 },
              ]}
            >
              Learning without limits.
            </Text>

            <Text style={styles.heroDescription}>
              LearnLite makes education more accessible
              through interactive learning, digital classrooms,
              offline-first experiences and AI-assisted
              educational technology.
            </Text>

            <View style={styles.actions}>
              <Button
                label="Start learning"
                onPress={() => router.push('/register')}
              />

              <Button
                label="Download Android"
                secondary
                onPress={() => open(APK)}
              />
            </View>

            <Text style={styles.small}>
              Available on the web and Android.
              {' '}Start with your email account.
            </Text>
          </View>

          <View
            style={[
              styles.heroVisual,
              { width: desktop ? 330 : '100%' },
            ]}
          >
            <Image
              source={screenshots[1].image}
              accessibilityLabel="LearnLite student dashboard"
              style={{
                width: '100%',
                height: desktop ? 480 : 390,
              }}
              resizeMode="contain"
            />
          </View>
        </View>

        {/* TECHNOLOGY */}

        <View style={styles.partners}>
          <Text style={styles.eyebrow}>
            BUILT WITH CLOUD AND AI TECHNOLOGY
          </Text>

          <View style={styles.partnerRow}>
            <Text style={[styles.partner, { color: '#4285F4' }]}>
              Google Cloud
            </Text>

            <Text style={[styles.partner, { color: '#6366F1' }]}>
              Gemini
            </Text>

            <Text style={[styles.partner, { color: '#568500' }]}>
              NVIDIA
            </Text>

            <Text style={[styles.partner, { color: '#C77D00' }]}>
              Firebase
            </Text>
          </View>
        </View>

        {/* FEATURES */}

        <View style={styles.section}>
          <SectionHeading
            eyebrow="THE LEARNLITE EXPERIENCE"
            title="Education built for everyone."
            body="Purposeful technology for learners and educators."
          />

          <View style={styles.grid}>
            {features.map((feature) => (
              <View
                key={feature.number}
                style={[styles.featureCard, { width: cardWidth }]}
              >
                <View style={styles.numberBadge}>
                  <Text style={styles.numberText}>
                    {feature.number}
                  </Text>
                </View>

                <Text style={styles.cardTitle}>
                  {feature.title}
                </Text>

                <Text style={styles.cardBody}>
                  {feature.body}
                </Text>
              </View>
            ))}
          </View>
        </View>

        {/* APPLICATION SHOWCASE */}

        <View style={styles.section}>
          <SectionHeading
            eyebrow="EXPLORE THE PRODUCT"
            title="See LearnLite in action."
            body="Real application interface previews, from the first lesson to classroom management."
          />

          <View style={styles.grid}>
            {screenshots.map((shot) => (
              <View
                key={shot.title}
                style={[
                  styles.screenshotCard,
                  { width: screenWidth },
                ]}
              >
                <Image
                  source={shot.image}
                  accessibilityLabel={shot.title}
                  style={{
                    width: '100%',
                    height: desktop ? 380 : 260,
                  }}
                  resizeMode="contain"
                />

                <Text style={styles.screenshotTitle}>
                  {shot.title}
                </Text>
              </View>
            ))}
          </View>

          <Text style={styles.small}>
            Interface previews from the mobile-formatted web
            application. Some offline features may differ by
            platform.
          </Text>
        </View>

        {/* MISSION */}

        <View
          style={[
            styles.mission,
            { padding: desktop ? 48 : 26 },
          ]}
        >
          <Text style={[styles.eyebrow, { color: '#BFDBFE' }]}>
            OUR PURPOSE • SDG 4
          </Text>

          <Text style={styles.missionTitle}>
            Quality education should not depend on
            connectivity.
          </Text>

          <Text style={styles.missionBody}>
            LearnLite was created to help bridge the digital
            learning divide, with particular attention to
            communities where reliable internet access cannot
            always be guaranteed.
          </Text>

          <Text style={styles.missionBody}>
            Our work is aligned with the United Nations
            Sustainable Development Goal 4: inclusive and
            equitable quality education.
          </Text>
        </View>

        {/* TECHNOLOGY ARCHITECTURE */}

        <View style={styles.section}>
          <SectionHeading
            eyebrow="ENGINEERED FOR THE CLOUD"
            title="A connected technology ecosystem."
            body="A cloud-native foundation designed for secure access, educational workflows and AI-assisted content."
          />

          <View style={styles.grid}>
            {[
              ['Cloud Run', 'Scalable backend API'],
              ['Firebase Auth', 'Secure user authentication'],
              ['Cloud Firestore', 'Application data'],
              ['FastAPI', 'Structured REST APIs'],
              ['Google Gemini', 'AI content generation'],
              ['NVIDIA Nemotron', 'AI claim verification'],
            ].map(([name, purpose]) => (
              <View
                key={name}
                style={[styles.techCard, { width: cardWidth }]}
              >
                <Text style={styles.cardTitle}>{name}</Text>
                <Text style={styles.cardBody}>{purpose}</Text>
              </View>
            ))}
          </View>
        </View>

        {/* TEAM */}

        <View style={styles.section}>
          <SectionHeading
            eyebrow="THE PEOPLE BEHIND LEARNLITE"
            title="One team. One shared vision."
            body="Five collaborators bringing engineering, education, leadership and quality together."
          />

          <View style={styles.grid}>
            {team.map((member) => (
              <View
                key={member.name}
                style={[styles.teamCard, { width: cardWidth }]}
              >
                <View style={styles.avatar}>
                  <Text style={styles.avatarText}>
                    {member.initials}
                  </Text>
                </View>

                <Text style={styles.cardTitle}>
                  {member.name}
                </Text>

                <Text style={styles.cardBody}>
                  {member.role}
                </Text>
              </View>
            ))}
          </View>
        </View>

        {/* FINAL CTA */}

        <View style={styles.finalCta}>
          <Text style={styles.sectionTitle}>
            Your next lesson starts here.
          </Text>

          <Text style={styles.sectionBody}>
            Discover a more accessible way to learn.
          </Text>

          <View style={styles.actions}>
            <Button
              label="Create an account"
              onPress={() => router.push('/register')}
            />

            <Button
              label="Sign in"
              secondary
              onPress={() => router.push('/login')}
            />
          </View>
        </View>

        {/* FOOTER */}

        <View style={styles.footer}>
          <Text style={styles.brandName}>LearnLite</Text>

          <Text style={styles.cardBody}>
            Built by the LearnLite Team for the
            MentorMe Collective Google Cloud Launchpad
            2026 Cohort.
          </Text>

          <View style={styles.footerLinks}>
            {[
              ['GitHub', GITHUB],
              ['API documentation', API],
              ['MMC submission', MMC],
              ['Android app', APK],
            ].map(([label, url]) => (
              <Pressable
                key={label}
                accessibilityRole="link"
                onPress={() => open(url)}
              >
                <Text style={styles.footerLink}>
                  {label}
                </Text>
              </Pressable>
            ))}
          </View>

          <Text style={styles.small}>
            © 2026 LearnLite Team.
          </Text>
        </View>

      </View>
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  page: {
    flex: 1,
    backgroundColor: '#FFFFFF',
  },
  container: {
    maxWidth: 1200,
  },
  nav: {
    minHeight: 88,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 10,
  },
  brand: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
  },
  logo: {
    width: 42,
    height: 42,
    borderRadius: 12,
  },
  brandName: {
    fontSize: 27,
    fontWeight: '800',
    color: NAVY,
  },
  hero: {
    backgroundColor: '#EFF6FF',
    borderRadius: 28,
    alignItems: 'center',
    gap: 32,
    marginTop: 10,
  },
  heroTitle: {
    fontWeight: '800',
    color: NAVY,
    letterSpacing: -1.8,
  },
  heroDescription: {
    fontSize: 19,
    lineHeight: 30,
    color: MUTED,
  },
  heroVisual: {
    borderRadius: 24,
    backgroundColor: '#DBEAFE',
    padding: 16,
    alignItems: 'center',
  },
  eyebrow: {
    color: BLUE,
    fontSize: 12,
    fontWeight: '800',
    letterSpacing: 1.5,
  },
  actions: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: 12,
  },
  button: {
    backgroundColor: BLUE,
    paddingHorizontal: 20,
    paddingVertical: 14,
    borderRadius: 10,
    minHeight: 46,
    alignItems: 'center',
    justifyContent: 'center',
    borderWidth: 1,
    borderColor: BLUE,
  },
  secondaryButton: {
    backgroundColor: '#FFFFFF',
    borderColor: '#CBD5E1',
  },
  buttonText: {
    color: '#FFFFFF',
    fontSize: 15,
    fontWeight: '700',
  },
  small: {
    fontSize: 13,
    lineHeight: 21,
    color: MUTED,
  },
  partners: {
    paddingVertical: 42,
    gap: 20,
    alignItems: 'center',
    borderBottomWidth: 1,
    borderColor: '#E2E8F0',
  },
  partnerRow: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    justifyContent: 'center',
    gap: 30,
  },
  partner: {
    fontSize: 23,
    fontWeight: '800',
  },
  section: {
    paddingVertical: 48,
    gap: 28,
  },
  sectionHeading: {
    gap: 10,
    alignItems: 'center',
    paddingHorizontal: 10,
  },
  sectionTitle: {
    fontSize: 34,
    color: NAVY,
    fontWeight: '800',
    textAlign: 'center',
  },
  sectionBody: {
    color: MUTED,
    fontSize: 17,
    lineHeight: 26,
    textAlign: 'center',
    maxWidth: 740,
  },
  grid: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: 16,
    justifyContent: 'center',
  },
  featureCard: {
    borderWidth: 1,
    borderColor: '#DCE5F0',
    borderRadius: 18,
    backgroundColor: '#FFFFFF',
    padding: 24,
    gap: 14,
  },
  numberBadge: {
    backgroundColor: '#EFF6FF',
    width: 46,
    height: 46,
    borderRadius: 12,
    justifyContent: 'center',
    alignItems: 'center',
  },
  numberText: {
    color: BLUE,
    fontWeight: '800',
    fontSize: 17,
  },
  cardTitle: {
    color: NAVY,
    fontWeight: '800',
    fontSize: 20,
  },
  cardBody: {
    color: MUTED,
    fontSize: 15,
    lineHeight: 24,
  },
  screenshotCard: {
    backgroundColor: '#F8FAFC',
    borderWidth: 1,
    borderColor: '#E2E8F0',
    borderRadius: 18,
    padding: 12,
    gap: 14,
  },
  screenshotTitle: {
    color: NAVY,
    fontSize: 15,
    fontWeight: '700',
    textAlign: 'center',
  },
  mission: {
    backgroundColor: NAVY,
    borderRadius: 26,
    gap: 18,
  },
  missionTitle: {
    color: '#FFFFFF',
    fontSize: 36,
    fontWeight: '800',
    maxWidth: 850,
  },
  missionBody: {
    fontSize: 17,
    color: '#DCE8FA',
    lineHeight: 28,
    maxWidth: 850,
  },
  techCard: {
    backgroundColor: '#F8FAFC',
    borderRadius: 16,
    padding: 23,
    gap: 8,
    borderWidth: 1,
    borderColor: '#E2E8F0',
  },
  teamCard: {
    backgroundColor: '#FFFFFF',
    borderWidth: 1,
    borderColor: '#DCE5F0',
    borderRadius: 18,
    padding: 22,
    gap: 9,
    alignItems: 'center',
  },
  avatar: {
    backgroundColor: '#DBEAFE',
    borderRadius: 40,
    width: 72,
    height: 72,
    justifyContent: 'center',
    alignItems: 'center',
  },
  avatarText: {
    color: BLUE,
    fontSize: 24,
    fontWeight: '800',
  },
  finalCta: {
    alignItems: 'center',
    backgroundColor: '#EFF6FF',
    padding: 32,
    borderRadius: 26,
    gap: 18,
    marginVertical: 24,
  },
  footer: {
    borderTopWidth: 1,
    borderColor: '#E2E8F0',
    paddingVertical: 36,
    gap: 18,
  },
  footerLinks: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: 22,
  },
  footerLink: {
    color: BLUE,
    fontSize: 15,
    fontWeight: '700',
  },
});
