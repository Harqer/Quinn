"use strict";
var __createBinding = (this && this.__createBinding) || (Object.create ? (function(o, m, k, k2) {
    if (k2 === undefined) k2 = k;
    var desc = Object.getOwnPropertyDescriptor(m, k);
    if (!desc || ("get" in desc ? !m.__esModule : desc.writable || desc.configurable)) {
      desc = { enumerable: true, get: function() { return m[k]; } };
    }
    Object.defineProperty(o, k2, desc);
}) : (function(o, m, k, k2) {
    if (k2 === undefined) k2 = k;
    o[k2] = m[k];
}));
var __exportStar = (this && this.__exportStar) || function(m, exports) {
    for (var p in m) if (p !== "default" && !Object.prototype.hasOwnProperty.call(exports, p)) __createBinding(exports, m, p);
};
Object.defineProperty(exports, "__esModule", { value: true });
require("./firebase"); // Initialize Firebase admin first
__exportStar(require("./api/live"), exports);
__exportStar(require("./api/podcast"), exports);
__exportStar(require("./api/music"), exports);
__exportStar(require("./api/media"), exports);
__exportStar(require("./external"), exports);
__exportStar(require("./agents/orchestrator"), exports);
__exportStar(require("./billing"), exports);
__exportStar(require("./spotifyTrends"), exports);
__exportStar(require("./worker"), exports);
__exportStar(require("./agents/chatAgent"), exports);
//# sourceMappingURL=index.js.map