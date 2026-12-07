import { createApp } from "vue";
import "@vt/design-tokens/tokens.css";
import "./index.css";
import App from "./App.vue";
import router from "./router";

createApp(App).use(router).mount("#root");
