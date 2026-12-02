//! Standalone AURA core primitives.
//! This crate is not yet linked into the Android APK in v0.1.

pub mod permissions {
    #[derive(Debug, Clone, Copy, PartialEq, Eq)]
    pub enum ActionRisk {
        ReadOnly,
        Reversible,
        Sensitive,
    }

    #[derive(Debug, Clone, Copy, PartialEq, Eq)]
    pub enum Decision {
        Allow,
        RequireConfirmation,
        Deny,
    }

    pub fn evaluate(
        risk: ActionRisk,
        user_confirmed: bool,
        capability_granted: bool,
    ) -> Decision {
        if !capability_granted {
            return Decision::Deny;
        }

        match risk {
            ActionRisk::ReadOnly | ActionRisk::Reversible => Decision::Allow,
            ActionRisk::Sensitive if user_confirmed => Decision::Allow,
            ActionRisk::Sensitive => Decision::RequireConfirmation,
        }
    }
}

pub mod routing {
    #[derive(Debug, Clone, PartialEq, Eq)]
    pub enum TaskKind {
        Conversation,
        Coding,
        Vision,
        ImageGeneration,
        VideoGeneration,
        Speech,
    }

    #[derive(Debug, Clone, PartialEq, Eq)]
    pub struct CapabilitySet {
        pub chat: bool,
        pub coding: bool,
        pub vision: bool,
        pub image: bool,
        pub video: bool,
        pub speech: bool,
    }

    pub fn supports(capabilities: &CapabilitySet, task: &TaskKind) -> bool {
        match task {
            TaskKind::Conversation => capabilities.chat,
            TaskKind::Coding => capabilities.coding || capabilities.chat,
            TaskKind::Vision => capabilities.vision,
            TaskKind::ImageGeneration => capabilities.image,
            TaskKind::VideoGeneration => capabilities.video,
            TaskKind::Speech => capabilities.speech,
        }
    }
}

pub mod planner {
    #[derive(Debug, Clone, PartialEq, Eq)]
    pub struct Step {
        pub title: String,
        pub requires_confirmation: bool,
    }

    pub fn validate_plan(steps: &[Step], max_steps: usize) -> Result<(), &'static str> {
        if steps.is_empty() {
            return Err("plan is empty");
        }
        if steps.len() > max_steps {
            return Err("plan exceeds configured step limit");
        }
        if steps.iter().any(|step| step.title.trim().is_empty()) {
            return Err("plan contains an empty step");
        }
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use super::permissions::{ActionRisk, Decision, evaluate};
    use super::planner::{Step, validate_plan};

    #[test]
    fn sensitive_action_requires_confirmation() {
        assert_eq!(
            evaluate(ActionRisk::Sensitive, false, true),
            Decision::RequireConfirmation
        );
    }

    #[test]
    fn missing_capability_is_denied() {
        assert_eq!(
            evaluate(ActionRisk::ReadOnly, true, false),
            Decision::Deny
        );
    }

    #[test]
    fn sensitive_action_is_allowed_after_confirmation() {
        assert_eq!(
            evaluate(ActionRisk::Sensitive, true, true),
            Decision::Allow
        );
    }

    #[test]
    fn reversible_action_is_allowed_when_capability_is_granted() {
        assert_eq!(
            evaluate(ActionRisk::Reversible, false, true),
            Decision::Allow
        );
    }

    #[test]
    fn plan_rejects_blank_steps() {
        let steps = vec![Step {
            title: "  ".into(),
            requires_confirmation: false,
        }];
        assert!(validate_plan(&steps, 10).is_err());
    }

    #[test]
    fn plan_rejects_too_many_steps() {
        let steps = vec![
            Step {
                title: "one".into(),
                requires_confirmation: false,
            },
            Step {
                title: "two".into(),
                requires_confirmation: true,
            },
        ];
        assert!(validate_plan(&steps, 1).is_err());
    }
}
